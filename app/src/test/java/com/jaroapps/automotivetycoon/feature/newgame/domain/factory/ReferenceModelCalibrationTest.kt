package com.jaroapps.automotivetycoon.feature.newgame.domain.factory

import com.jaroapps.automotivetycoon.core.domain.model.CurrencyCode
import com.jaroapps.automotivetycoon.core.domain.model.MarketSegment
import com.jaroapps.automotivetycoon.core.domain.model.Money
import com.jaroapps.automotivetycoon.core.domain.model.StrategicProfile
import com.jaroapps.automotivetycoon.feature.newgame.domain.model.NewGameConfig
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.roundToLong

/**
 * Golden calibration values transcribed from the pinned research prototype:
 * AutomotiveTycoonMathematicalModel@fbab5fd0707ba4cb573ff11b1a3005f37b82be22.
 *
 * The test intentionally checks only the shared initial-state contract. Runtime
 * market/AI/lifecycle behavior is not equivalent between the prototype and game.
 */
class ReferenceModelCalibrationTest {

    @Test
    fun playerPriceQualityCostAndCapacityMatchPinnedReferenceProfiles() {
        PROFILE_FIXTURES.forEachIndexed { index, fixture ->
            val state = NewGameFactory().create(
                NewGameConfig(
                    companyName = "Parity " + fixture.profile.name,
                    brandName = "Parity",
                    strategicProfile = fixture.profile,
                    targetSegment = fixture.segment,
                    initialCapitalMajorUnits = NewGameConfig.DEFAULT_INITIAL_CAPITAL,
                    currency = CurrencyCode.USD,
                    directorArchetype = null,
                    worldSeed = 31_000L + index
                )
            )
            val company = state.companies.getValue(state.playerCompanyId)
            val product = state.products.getValue(company.productIds.single())
            val basePrice = Money.fromMajorUnits(fixture.referencePriceMajorUnits, CurrencyCode.USD)
            val expectedListPrice = scaled(basePrice, fixture.priceMultiplier)
            val expectedUnitCost = scaled(expectedListPrice, fixture.productionCostRatio)
            val expectedCapacity = (STARTING_CAPACITY_UNITS * fixture.capacityMultiplier).roundToLong()

            assertEquals("List price for ${fixture.profile}", expectedListPrice, product.listPrice)
            assertEquals("Unit production cost for ${fixture.profile}", expectedUnitCost, product.unitProductionCost)
            assertEquals("Quality for ${fixture.profile}", fixture.quality, product.qualityIndex, 0.0)
            assertEquals("Capacity for ${fixture.profile}", expectedCapacity, company.productionCapacityUnitsPerQuarter)
        }
    }

    @Test
    fun everyStartingAiProductUsesItsOfferPriceAsTheProductionCostRatioBase() {
        val state = NewGameFactory().create(
            NewGameConfig(
                companyName = "Calibration Motors",
                brandName = "Calibration",
                strategicProfile = StrategicProfile.MASS_MARKET,
                targetSegment = MarketSegment.ECONOMY,
                worldSeed = 31_050L
            )
        )
        val fixtures = PROFILE_FIXTURES.associateBy { it.profile }

        state.companies.values.filter { it.id != state.playerCompanyId }.forEach { company ->
            val fixture = fixtures.getValue(company.strategicProfile)
            val product = state.products.getValue(company.productIds.single())
            assertEquals(
                "AI unit production cost for ${company.strategicProfile}",
                scaled(product.listPrice, fixture.productionCostRatio),
                product.unitProductionCost
            )
        }
    }

    @Test
    fun initialSegmentBuyersBudgetsPreferencesAndSensitivityMatchPinnedReference() {
        val state = NewGameFactory().create(
            NewGameConfig(
                companyName = "Calibration Motors",
                brandName = "Calibration",
                strategicProfile = StrategicProfile.MASS_MARKET,
                targetSegment = MarketSegment.ECONOMY,
                worldSeed = 31_100L
            )
        )

        SEGMENT_FIXTURES.forEach { fixture ->
            val actual = state.market.segments.getValue(fixture.segment)
            assertEquals("Potential buyers for ${fixture.segment}", fixture.initialBuyers, actual.potentialBuyers)
            assertEquals(
                "Average buyer budget for ${fixture.segment}",
                Money.fromMajorUnits(fixture.averageBuyerBudgetMajorUnits, CurrencyCode.USD),
                actual.averageBuyerBudget
            )
            assertEquals("Preference weight for ${fixture.segment}", fixture.initialPreference, actual.preferenceIndex, 0.0)
            assertEquals(
                "Normalized price sensitivity for ${fixture.segment}",
                fixture.referencePriceElasticity / PRICE_ELASTICITY_NORMALIZATION,
                actual.priceSensitivity,
                0.0
            )
        }
    }

    @Test
    fun initialPlayerBrandSignalsMatchPinnedPrototypeInitialization() {
        PROFILE_FIXTURES.forEachIndexed { index, fixture ->
            val state = NewGameFactory().create(
                NewGameConfig(
                    companyName = "Brand parity " + fixture.profile.name,
                    brandName = "Brand parity",
                    strategicProfile = fixture.profile,
                    targetSegment = fixture.segment,
                    worldSeed = 31_200L + index
                )
            )
            val company = state.companies.getValue(state.playerCompanyId)
            val brand = state.brands.getValue(company.brandIds.single())

            assertEquals(INITIAL_BRAND_AWARENESS, brand.awareness, 0.0)
            assertEquals(0.48 + fixture.quality * 0.22, brand.reputation, 1e-12)
            assertEquals(0.50 + fixture.quality * 0.20, brand.satisfaction, 1e-12)
            SEGMENT_FIXTURES.forEach { segment ->
                val expectedLoyalty = if (segment.segment == fixture.segment) {
                    0.15 + INITIAL_BRAND_AWARENESS * 0.10
                } else {
                    0.03 + INITIAL_BRAND_AWARENESS * 0.04
                }
                assertEquals(expectedLoyalty, brand.loyaltyBySegment.getValue(segment.segment), 1e-12)
            }
        }
    }

    private fun scaled(amount: Money, factor: Double): Money =
        Money(
            minorUnits = kotlin.math.round(amount.minorUnits.toDouble() * factor).toLong(),
            currency = amount.currency
        )

    private data class ProfileFixture(
        val profile: StrategicProfile,
        val segment: MarketSegment,
        val referencePriceMajorUnits: Long,
        val priceMultiplier: Double,
        val quality: Double,
        val productionCostRatio: Double,
        val capacityMultiplier: Double
    )

    private data class SegmentFixture(
        val segment: MarketSegment,
        val initialBuyers: Long,
        val averageBuyerBudgetMajorUnits: Long,
        val initialPreference: Double,
        val referencePriceElasticity: Double
    )

    private companion object {
        const val STARTING_CAPACITY_UNITS = 6_500.0
        const val INITIAL_BRAND_AWARENESS = 0.52
        const val PRICE_ELASTICITY_NORMALIZATION = 2.0

        val PROFILE_FIXTURES = listOf(
            ProfileFixture(StrategicProfile.MASS_MARKET, MarketSegment.ECONOMY, 20_000L, 0.88, 0.62, 0.89, 1.35),
            ProfileFixture(StrategicProfile.FAMILY, MarketSegment.FAMILY, 31_000L, 0.98, 0.76, 0.92, 1.00),
            ProfileFixture(StrategicProfile.SUV, MarketSegment.SUV, 38_000L, 1.02, 0.72, 0.94, 0.95),
            ProfileFixture(StrategicProfile.SPORT, MarketSegment.SPORT, 56_000L, 1.22, 0.88, 0.98, 0.55),
            ProfileFixture(StrategicProfile.PREMIUM, MarketSegment.PREMIUM, 72_000L, 1.28, 0.92, 1.00, 0.58),
            ProfileFixture(StrategicProfile.NICHE, MarketSegment.SPORT, 56_000L, 1.38, 0.95, 0.91, 0.30)
        )

        val SEGMENT_FIXTURES = listOf(
            SegmentFixture(MarketSegment.ECONOMY, 30_000L, 20_000L, 0.30, 1.75),
            SegmentFixture(MarketSegment.FAMILY, 25_000L, 32_860L, 0.25, 1.45),
            SegmentFixture(MarketSegment.SUV, 20_000L, 41_800L, 0.20, 1.20),
            SegmentFixture(MarketSegment.SPORT, 10_000L, 68_320L, 0.10, 1.00),
            SegmentFixture(MarketSegment.PREMIUM, 15_000L, 93_600L, 0.15, 0.70)
        )
    }
}
