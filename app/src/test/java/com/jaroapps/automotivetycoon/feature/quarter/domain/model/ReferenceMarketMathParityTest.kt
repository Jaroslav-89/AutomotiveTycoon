package com.jaroapps.automotivetycoon.feature.quarter.domain.model

import kotlin.math.exp
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Verifies that the game's normalized 0..1 sensitivity reconstructs the exact
 * price-elasticity curve from the pinned reference prototype.
 */
class ReferenceMarketMathParityTest {

    @Test
    fun affordabilityCurveMatchesPinnedReferenceElasticityAcrossPriceRatios() {
        SEGMENTS.forEach { segment ->
            PRICE_TO_BUDGET_RATIOS.forEach { ratio ->
                val sensitivity = segment.referenceElasticity / ELASTICITY_NORMALIZATION
                val expectedExponent = (
                    4.0 * segment.referenceElasticity * (ratio - 1.0)
                ).coerceIn(-30.0, 30.0)
                val expected = (1.0 / (1.0 + exp(expectedExponent))).coerceIn(0.08, 1.0)
                val actual = affordabilityMultiplier(
                    priceSensitivity = sensitivity,
                    averageOfferPriceMajorUnits = 100_000.0 * ratio,
                    averageBuyerBudgetMajorUnits = 100_000.0
                )

                assertEquals(
                    "${segment.name} affordability at price/budget ratio ${ratio}",
                    expected,
                    actual,
                    1e-12
                )
            }
        }
    }

    private data class SegmentReference(
        val name: String,
        val referenceElasticity: Double
    )

    private companion object {
        const val ELASTICITY_NORMALIZATION = 2.0
        val PRICE_TO_BUDGET_RATIOS = listOf(0.70, 0.85, 0.95, 1.0, 1.05, 1.15, 1.30, 1.60)
        val SEGMENTS = listOf(
            SegmentReference("ECONOMY", 1.75),
            SegmentReference("FAMILY", 1.45),
            SegmentReference("SUV", 1.20),
            SegmentReference("SPORT", 1.00),
            SegmentReference("PREMIUM", 0.70)
        )
    }
}
