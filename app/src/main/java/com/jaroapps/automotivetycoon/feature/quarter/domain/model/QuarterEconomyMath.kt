package com.jaroapps.automotivetycoon.feature.quarter.domain.model

import com.jaroapps.automotivetycoon.core.domain.model.Brand
import com.jaroapps.automotivetycoon.core.domain.model.CurrencyCode
import com.jaroapps.automotivetycoon.core.domain.model.GameState
import com.jaroapps.automotivetycoon.core.domain.model.MarketSegment
import com.jaroapps.automotivetycoon.core.domain.model.Money
import com.jaroapps.automotivetycoon.core.domain.model.VehicleModel
import java.math.BigInteger
import kotlin.math.floor
import kotlin.math.roundToLong

/** Exact integer money helpers used at explicit economic rounding boundaries. */
internal fun Money.toMajorUnits(): Double =
    minorUnits.toDouble() / currency.minorUnitsPerMajorUnit

internal fun Money.scaleByBasisPoints(basisPoints: Long): Money {
    require(basisPoints >= 0L) { "A money multiplier cannot be negative." }
    val numerator = BigInteger.valueOf(minorUnits)
        .multiply(BigInteger.valueOf(basisPoints))
    val rounded = numerator.add(BigInteger.valueOf(5_000L))
        .divide(BigInteger.valueOf(10_000L))
    return Money(rounded.longValueExact(), currency)
}

internal fun Money.proportionalShare(numerator: Long, denominator: Long): Money {
    require(numerator >= 0L && denominator > 0L && numerator <= denominator) {
        "A money allocation ratio must be between zero and one."
    }
    val scaled = BigInteger.valueOf(minorUnits)
        .multiply(BigInteger.valueOf(numerator))
    val rounded = scaled.add(BigInteger.valueOf(denominator / 2L))
        .divide(BigInteger.valueOf(denominator))
    return Money(rounded.longValueExact(), currency)
}

internal fun Money.scaleByFactor(factor: Double): Money {
    require(factor.isFinite() && factor >= 0.0) {
        "A money multiplier must be finite and non-negative."
    }
    val basisPoints = (factor * 10_000.0).roundToLong()
    return scaleByBasisPoints(basisPoints)
}

internal fun moneyFromMajorUnits(
    majorUnits: Long,
    currency: CurrencyCode
): Money = Money.fromMajorUnits(majorUnits, currency)

/** Reference market tuning kept separate from stable MarketSegment identity. */
internal data class MarketSegmentEconomyParameters(
    val referencePriceMajorUnits: Long,
    val fixedOverheadMultiplier: Double,
    val designObsolescenceRate: Double
)

internal fun MarketSegment.economyParameters(): MarketSegmentEconomyParameters = when (this) {
    MarketSegment.ECONOMY -> MarketSegmentEconomyParameters(20_000L, 0.90, 0.006)
    MarketSegment.FAMILY -> MarketSegmentEconomyParameters(31_000L, 1.00, 0.007)
    MarketSegment.SUV -> MarketSegmentEconomyParameters(38_000L, 1.10, 0.009)
    MarketSegment.SPORT -> MarketSegmentEconomyParameters(56_000L, 1.30, 0.014)
    MarketSegment.PREMIUM -> MarketSegmentEconomyParameters(72_000L, 1.55, 0.015)
}

internal fun affordabilityMultiplier(
    priceSensitivity: Double,
    averageOfferPriceMajorUnits: Double,
    averageBuyerBudgetMajorUnits: Double
): Double {
    require(priceSensitivity.isFinite() && priceSensitivity in 0.0..1.0) {
        "Price sensitivity must be normalized between zero and one."
    }
    if (!averageOfferPriceMajorUnits.isFinite() || averageOfferPriceMajorUnits <= 0.0 ||
        !averageBuyerBudgetMajorUnits.isFinite() || averageBuyerBudgetMajorUnits <= 0.0
    ) return 1.0

    // Stored game sensitivity is normalized as reference elasticity / 2.
    // Multiplying by 8 reconstructs the prototype's 4 * rawElasticity curve.
    val exponent = (
        8.0 * priceSensitivity *
            (averageOfferPriceMajorUnits / averageBuyerBudgetMajorUnits - 1.0)
    ).coerceIn(-30.0, 30.0)
    return (1.0 / (1.0 + kotlin.math.exp(exponent))).coerceIn(0.08, 1.0)
}

internal fun modelAgeAppealMultiplier(segment: MarketSegment, ageQuarters: Int): Double =
    (1.0 - ageQuarters.coerceAtLeast(0) *
        segment.economyParameters().designObsolescenceRate).coerceAtLeast(0.48)

internal fun brandAppealMultiplier(brand: Brand, segment: MarketSegment): Double = (
    0.82 + brand.awareness * 0.08 + brand.reputation * 0.08 +
        brand.satisfaction * 0.08 + brand.loyaltyBySegment.getValue(segment) * 0.13
    ).coerceIn(0.75, 1.20)

/**
 * Initial-state offer score shared with the pinned reference model.
 *
 * The prototype multiplies this score by a specialization-learning factor.
 * The current game has no persisted specialization experience, so the factor
 * is exactly 1.0 here; this is formula parity at zero specialization experience,
 * not a claim that the learning curve has been ported.
 */
internal fun offerAttractiveness(
    product: VehicleModel,
    state: GameState,
    segment: MarketSegment
): Double {
    val brand = requireNotNull(state.brands[product.brandId]) {
        "Product ${product.id.value} references a missing brand."
    }
    val referencePrice = segment.economyParameters().referencePriceMajorUnits.toDouble()
    val price = product.listPrice.toMajorUnits().coerceAtLeast(1.0)
    val priceFit = (referencePrice / price).coerceIn(0.42, 1.75)
    val qualityFit = 0.68 + product.qualityIndex * 0.58
    val brandFit = brandAppealMultiplier(brand, segment)
    val ageFit = modelAgeAppealMultiplier(segment, product.modelAgeQuarters)
    val specializationFit = 1.0
    return (priceFit * qualityFit * brandFit * ageFit * specializationFit)
        .coerceAtLeast(0.015)
}

internal fun weightedLongAllocation(
    total: Long,
    weights: List<Pair<String, Double>>
): Map<String, Long> {
    require(total >= 0L)
    if (weights.isEmpty() || total == 0L) return weights.associate { it.first to 0L }
    require(weights.all { it.second.isFinite() && it.second >= 0.0 })
    val weightTotal = weights.sumOf { it.second }
    if (weightTotal <= 0.0) return weights.associate { it.first to 0L }

    data class Share(val key: String, val base: Long, val remainder: Double)
    val shares = weights.map { (key, weight) ->
        val exact = total.toDouble() * weight / weightTotal
        val base = floor(exact).toLong().coerceIn(0L, total)
        Share(key, base, exact - base.toDouble())
    }
    val allocation = shares.associate { it.key to it.base }.toMutableMap()
    var remainder = total - shares.sumOf { it.base }
    shares.sortedWith(compareByDescending<Share> { it.remainder }.thenBy { it.key })
        .forEach { share ->
            if (remainder > 0L) {
                allocation[share.key] = Math.addExact(allocation.getValue(share.key), 1L)
                remainder--
            }
        }
    return allocation
}

/** Deterministic SplitMix64 stream. The advanced state is written back to GameState. */
internal class QuarterRandom(initialState: Long) {
    var state: Long = initialState
        private set

    fun nextDouble(minimum: Double = 0.0, maximum: Double = 1.0): Double {
        require(minimum.isFinite() && maximum.isFinite() && maximum >= minimum)
        state += -7046029254386353131L
        var value = state
        value = (value xor (value ushr 30)) * -4658895280553007687L
        value = (value xor (value ushr 27)) * -7723592293110705685L
        value = value xor (value ushr 31)
        val unit = (value ushr 11).toDouble() / 9_007_199_254_740_992.0
        return minimum + (maximum - minimum) * unit
    }
}
