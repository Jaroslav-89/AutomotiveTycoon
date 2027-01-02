package com.jaroapps.automotivetycoon.feature.growth.domain.model

import com.jaroapps.automotivetycoon.core.domain.model.MarketSegment
import com.jaroapps.automotivetycoon.core.domain.model.Money
import java.math.BigInteger

enum class LicensedTechnologyKind {
    VEHICLE_PLATFORM,
    POWERTRAIN
}

/**
 * Commercial terms for an offer to license existing technology.
 *
 * The offer describes rights and costs only. It does not grant hidden quality,
 * demand, cost or growth multipliers. Those effects require later engineering
 * and quarter-settlement integration.
 */
data class TechnologyLicenseOffer(
    val id: String,
    val licensorName: String,
    val technologyName: String,
    val kind: LicensedTechnologyKind,
    val upfrontFee: Money,
    val royaltyBasisPoints: Int,
    val durationQuarters: Int,
    val eligibleSegments: Set<MarketSegment>,
    val maximumLicensedModels: Int,
    val territory: String,
    val sublicensingAllowed: Boolean
) {
    init {
        require(id.isNotBlank())
        require(licensorName.isNotBlank())
        require(technologyName.isNotBlank())
        require(!upfrontFee.isNegative())
        require(royaltyBasisPoints in 0..10_000)
        require(durationQuarters > 0)
        require(eligibleSegments.isNotEmpty())
        require(maximumLicensedModels > 0)
        require(territory.isNotBlank())
    }

    fun permits(segment: MarketSegment, currentlyLicensedModels: Int): Boolean =
        currentlyLicensedModels >= 0 &&
            segment in eligibleSegments &&
            currentlyLicensedModels < maximumLicensedModels
}

/** Calculates royalties on actual recognized sales revenue, never forecast revenue. */
object TechnologyRoyaltyCalculator {
    fun calculate(recognizedRevenue: Money, royaltyBasisPoints: Int): Money {
        require(!recognizedRevenue.isNegative()) { "Recognized revenue cannot be negative." }
        require(royaltyBasisPoints in 0..10_000) {
            "Royalty rate must be between 0% and 100%."
        }
        if (recognizedRevenue.isZero() || royaltyBasisPoints == 0) {
            return Money.zero(recognizedRevenue.currency)
        }
        val roundedMinorUnits = BigInteger.valueOf(recognizedRevenue.minorUnits)
            .multiply(BigInteger.valueOf(royaltyBasisPoints.toLong()))
            .add(BigInteger.valueOf(5_000L))
            .divide(BigInteger.valueOf(10_000L))
            .longValueExact()
        return Money(roundedMinorUnits, recognizedRevenue.currency)
    }
}
