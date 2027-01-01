package com.jaroapps.automotivetycoon.feature.products.domain.model

import com.jaroapps.automotivetycoon.core.domain.model.BrandId
import com.jaroapps.automotivetycoon.core.domain.model.CompanyId
import com.jaroapps.automotivetycoon.core.domain.model.CurrencyCode
import com.jaroapps.automotivetycoon.core.domain.model.MarketSegment
import com.jaroapps.automotivetycoon.core.domain.model.Money
import com.jaroapps.automotivetycoon.core.domain.model.VehicleDevelopmentStatus
import com.jaroapps.automotivetycoon.core.domain.model.VehicleDevelopmentDuration
import com.jaroapps.automotivetycoon.core.domain.model.VehicleDevelopmentProject
import com.jaroapps.automotivetycoon.core.domain.model.VehicleDevelopmentProjectId
import com.jaroapps.automotivetycoon.core.domain.model.VehicleDevelopmentRisk
import java.math.BigInteger
import kotlin.math.roundToLong

/** Deterministic first-pass specification and cost estimate for a new vehicle programme. */
object VehicleDevelopmentProjectFactory {

    fun create(
        id: VehicleDevelopmentProjectId,
        companyId: CompanyId,
        brandId: BrandId,
        modelName: String,
        targetSegment: MarketSegment,
        duration: VehicleDevelopmentDuration,
        risk: VehicleDevelopmentRisk,
        pricePositionBasisPoints: Long = 10_000L,
        targetQualityIndex: Double = 0.74,
        currency: CurrencyCode
    ): VehicleDevelopmentProject {
        require(pricePositionBasisPoints in 8_000L..14_000L) {
            "Price positioning must be between 80% and 140% of the segment reference price."
        }
        require(targetQualityIndex.isFinite() && targetQualityIndex in 0.50..0.98) {
            "Target quality must be between 0.50 and 0.98."
        }

        val referencePrice = referencePrice(targetSegment)
        val unitCostRatio = unitCostRatio(targetSegment)
        val listPrice = scaledMoney(referencePrice, pricePositionBasisPoints, currency)
        val unitProductionCost = Money.fromMajorUnits(
            (referencePrice * unitCostRatio).roundToLong(),
            currency
        )
        val budget = estimatedBudget(targetSegment, duration, risk, currency)

        return VehicleDevelopmentProject(
            id = id,
            companyId = companyId,
            brandId = brandId,
            modelName = modelName.trim(),
            targetSegment = targetSegment,
            listPrice = listPrice,
            unitProductionCost = unitProductionCost,
            targetQualityIndex = targetQualityIndex,
            duration = duration,
            risk = risk,
            totalBudget = budget,
            amountPaid = Money.zero(currency),
            quartersCompleted = 0,
            status = VehicleDevelopmentStatus.IN_PROGRESS
        )
    }

    fun estimatedBudget(
        segment: MarketSegment,
        duration: VehicleDevelopmentDuration,
        risk: VehicleDevelopmentRisk,
        currency: CurrencyCode
    ): Money {
        val segmentMultiplier = when (segment) {
            MarketSegment.ECONOMY -> 8_500L
            MarketSegment.FAMILY -> 10_000L
            MarketSegment.SUV -> 11_000L
            MarketSegment.SPORT -> 13_000L
            MarketSegment.PREMIUM -> 15_500L
        }
        val numerator = BigInteger.valueOf(duration.baseBudgetMajorUnits)
            .multiply(BigInteger.valueOf(currency.minorUnitsPerMajorUnit))
            .multiply(BigInteger.valueOf(segmentMultiplier))
            .multiply(BigInteger.valueOf(risk.budgetMultiplierBasisPoints))
        val denominator = BigInteger.valueOf(100_000_000L)
        val rounded = numerator.add(denominator.divide(BigInteger.valueOf(2L)))
            .divide(denominator)
            .longValueExact()
        return Money(rounded.coerceAtLeast(1L), currency)
    }

    private fun scaledMoney(
        majorUnits: Long,
        basisPoints: Long,
        currency: CurrencyCode
    ): Money {
        val numerator = BigInteger.valueOf(majorUnits)
            .multiply(BigInteger.valueOf(basisPoints))
        val rounded = numerator.add(BigInteger.valueOf(5_000L))
            .divide(BigInteger.valueOf(10_000L))
            .longValueExact()
        return Money.fromMajorUnits(rounded, currency)
    }

    private fun referencePrice(segment: MarketSegment): Long = when (segment) {
        MarketSegment.ECONOMY -> 20_000L
        MarketSegment.FAMILY -> 31_000L
        MarketSegment.SUV -> 38_000L
        MarketSegment.SPORT -> 56_000L
        MarketSegment.PREMIUM -> 72_000L
    }

    private fun unitCostRatio(segment: MarketSegment): Double = when (segment) {
        MarketSegment.ECONOMY -> 0.79
        MarketSegment.FAMILY -> 0.72
        MarketSegment.SUV -> 0.75
        MarketSegment.SPORT -> 0.80
        MarketSegment.PREMIUM -> 0.83
    }
}
