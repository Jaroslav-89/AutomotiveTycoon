package com.jaroapps.automotivetycoon.feature.quarter.domain.model

import com.jaroapps.automotivetycoon.core.domain.model.Brand
import com.jaroapps.automotivetycoon.core.domain.model.CurrencyCode
import com.jaroapps.automotivetycoon.core.domain.model.GameState
import com.jaroapps.automotivetycoon.core.domain.model.MarketSegment
import com.jaroapps.automotivetycoon.core.domain.model.Money
import com.jaroapps.automotivetycoon.core.domain.model.ProductStatus
import com.jaroapps.automotivetycoon.core.domain.model.StrategicProfile
import com.jaroapps.automotivetycoon.core.domain.model.VehicleModel
import com.jaroapps.automotivetycoon.feature.newgame.domain.factory.NewGameFactory
import com.jaroapps.automotivetycoon.feature.newgame.domain.model.NewGameConfig
import kotlin.math.abs
import kotlin.math.roundToLong
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Formula-level comparison with
 * AutomotiveTycoonMathematicalModel@fbab5fd0707ba4cb573ff11b1a3005f37b82be22.
 *
 * Brand signals are explicitly normalized to the prototype's initial-brand
 * formula; this test does not claim that the default AI brand seeds or the
 * complete quarterly market engines are identical.
 */
class ReferenceOfferAttractivenessParityTest {

    @Test
    fun initialOfferAttractivenessMatchesPinnedReferenceFormulaAcrossProfilesPricesAndAges() {
        PROFILE_FIXTURES.forEachIndexed { index, fixture ->
            val initialState = alignedState(
                profile = fixture.profile,
                segment = fixture.segment,
                seed = 41_000L + index
            )
            val product = initialState.products.values.single {
                initialState.brands.getValue(it.brandId).companyId == initialState.playerCompanyId
            }
            val brand = initialState.brands.getValue(product.brandId)
            val referencePrice = fixture.segment.economyParameters().referencePriceMajorUnits.toDouble()

            PRICE_TO_REFERENCE_PRICE_RATIOS.forEach { ratio ->
                MODEL_AGES_QUARTERS.forEach { ageQuarters ->
                    val offerPrice = Money.fromMajorUnits(
                        (referencePrice * ratio).roundToLong(),
                        CurrencyCode.USD
                    )
                    val agedProduct = product.copy(
                        listPrice = offerPrice,
                        modelAgeQuarters = ageQuarters
                    )
                    val state = initialState.copy(
                        products = initialState.products + (product.id to agedProduct)
                    )

                    val expected = referenceFormula(
                        product = agedProduct,
                        brand = brand,
                        segment = fixture.segment
                    )
                    val actual = offerAttractiveness(
                        product = agedProduct,
                        state = state,
                        segment = fixture.segment
                    )

                    assertEquals(
                        "${fixture.profile} at price ratio $ratio and age $ageQuarters",
                        expected,
                        actual,
                        1e-12
                    )
                }
            }
        }
    }

    @Test
    fun withinSegmentAllocationPreservesReferenceAttractivenessSharesWithinOneBuyer() {
        // Both the reference runner (six companies: player + five competitors)
        // and the game start with two ECONOMY offers for a MASS_MARKET player.
        val state = alignedState(
            profile = StrategicProfile.MASS_MARKET,
            segment = MarketSegment.ECONOMY,
            seed = 41_100L
        )
        val offers = state.products.values.filter {
            it.status == ProductStatus.ACTIVE && it.targetSegment == MarketSegment.ECONOMY
        }
        assertEquals("The matched ECONOMY fixture must contain player and Aster offers.", 2, offers.size)

        val scores = offers.map { product ->
            product.id.value to offerAttractiveness(product, state, MarketSegment.ECONOMY)
        }
        val totalBuyers = 30_000L
        val allocated = weightedLongAllocation(totalBuyers, scores)
        val totalScore = scores.sumOf { it.second }

        assertEquals(totalBuyers, allocated.values.sum())
        scores.forEach { (productId, score) ->
            val expectedShare = score / totalScore
            val actualShare = allocated.getValue(productId).toDouble() / totalBuyers
            assertTrue(
                "Reference share for $productId should differ by no more than one buyer.",
                abs(actualShare - expectedShare) <= 1.0 / totalBuyers + 1e-12
            )
        }
    }

    private fun alignedState(
        profile: StrategicProfile,
        segment: MarketSegment,
        seed: Long
    ): GameState {
        val state = NewGameFactory().create(
            NewGameConfig(
                companyName = "Reference Fixture Motors",
                brandName = "Reference Fixture",
                strategicProfile = profile,
                targetSegment = segment,
                initialCapitalMajorUnits = 250_000_000L,
                currency = CurrencyCode.USD,
                directorArchetype = null,
                worldSeed = seed
            )
        )
        val productByBrand = state.products.values.associateBy { it.brandId }
        val alignedBrands = state.brands.mapValues { (brandId, brand) ->
            val product = requireNotNull(productByBrand[brandId])
            val awareness = INITIAL_REFERENCE_AWARENESS
            val reputation = 0.48 + product.qualityIndex * 0.22
            val satisfaction = 0.50 + product.qualityIndex * 0.20
            val loyalty = MarketSegment.entries.associateWith { candidate ->
                if (candidate == product.targetSegment) {
                    0.15 + awareness * 0.10
                } else {
                    0.03 + awareness * 0.04
                }
            }
            Brand(
                id = brand.id,
                companyId = brand.companyId,
                name = brand.name,
                awareness = awareness,
                reputation = reputation,
                satisfaction = satisfaction,
                loyaltyBySegment = loyalty
            )
        }
        return state.copy(brands = alignedBrands)
    }

    private fun referenceFormula(
        product: VehicleModel,
        brand: Brand,
        segment: MarketSegment
    ): Double {
        val referencePrice = segment.economyParameters().referencePriceMajorUnits.toDouble()
        val offerPrice = product.listPrice.toMajorUnits().coerceAtLeast(1.0)
        val priceFit = (referencePrice / offerPrice).coerceIn(0.42, 1.75)
        val qualityFit = 0.68 + product.qualityIndex * 0.58
        val brandFit = (
            0.82 + brand.awareness * 0.08 + brand.reputation * 0.08 +
                brand.satisfaction * 0.08 +
                brand.loyaltyBySegment.getValue(segment) * 0.13
            ).coerceIn(0.75, 1.20)
        val ageFit = (
            1.0 - product.modelAgeQuarters * segment.economyParameters().designObsolescenceRate
            ).coerceAtLeast(0.48)
        // The prototype's learning multiplier is 1.0 at zero experience.
        return (priceFit * qualityFit * brandFit * ageFit).coerceAtLeast(0.015)
    }

    private data class ProfileFixture(
        val profile: StrategicProfile,
        val segment: MarketSegment
    )

    private companion object {
        const val INITIAL_REFERENCE_AWARENESS = 0.52
        val PRICE_TO_REFERENCE_PRICE_RATIOS = listOf(0.40, 0.70, 0.85, 1.00, 1.15, 1.30, 1.60, 2.50)
        val MODEL_AGES_QUARTERS = listOf(0, 12, 36, 72, 100)
        val PROFILE_FIXTURES = listOf(
            ProfileFixture(StrategicProfile.MASS_MARKET, MarketSegment.ECONOMY),
            ProfileFixture(StrategicProfile.FAMILY, MarketSegment.FAMILY),
            ProfileFixture(StrategicProfile.SUV, MarketSegment.SUV),
            ProfileFixture(StrategicProfile.SPORT, MarketSegment.SPORT),
            ProfileFixture(StrategicProfile.PREMIUM, MarketSegment.PREMIUM),
            ProfileFixture(StrategicProfile.NICHE, MarketSegment.SPORT)
        )
    }
}
