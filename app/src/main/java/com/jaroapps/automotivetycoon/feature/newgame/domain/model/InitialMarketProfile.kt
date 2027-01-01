package com.jaroapps.automotivetycoon.feature.newgame.domain.model

import com.jaroapps.automotivetycoon.core.domain.model.MarketSegment

/**
 * Starting market calibration from the current mathematical-model prototype.
 * Sensitivity is normalized to the 0..1 domain used by the game state.
 */
internal data class InitialSegmentProfile(
    val referencePriceMajorUnits: Long,
    val buyerBudgetMajorUnits: Long,
    val initialPreference: Double,
    val priceSensitivity: Double
)

internal fun initialSegmentProfile(segment: MarketSegment): InitialSegmentProfile =
    when (segment) {
        MarketSegment.ECONOMY -> InitialSegmentProfile(20_000L, 20_000L, 0.30, 0.875)
        MarketSegment.FAMILY -> InitialSegmentProfile(31_000L, 32_860L, 0.25, 0.725)
        MarketSegment.SUV -> InitialSegmentProfile(38_000L, 41_800L, 0.20, 0.600)
        MarketSegment.SPORT -> InitialSegmentProfile(56_000L, 68_320L, 0.10, 0.500)
        MarketSegment.PREMIUM -> InitialSegmentProfile(72_000L, 93_600L, 0.15, 0.350)
    }
