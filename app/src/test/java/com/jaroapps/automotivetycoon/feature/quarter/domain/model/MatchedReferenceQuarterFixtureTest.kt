package com.jaroapps.automotivetycoon.feature.quarter.domain.model

import com.jaroapps.automotivetycoon.core.domain.model.*
import com.jaroapps.automotivetycoon.feature.newgame.domain.factory.NewGameFactory
import com.jaroapps.automotivetycoon.feature.newgame.domain.model.NewGameConfig
import kotlin.math.abs
import kotlin.math.exp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * One-quarter controlled fixture for the common subset of the pinned reference
 * and game engines. It compares common formulas, then records the game's full
 * production, inventory and accounting ledger.
 *
 * The pinned prototype does not expose a serializable one-quarter transition
 * or accept external company/market/order snapshots. This is not a direct
 * SimulationEngine.run() execution with the same fixture inputs.
 */
class MatchedReferenceQuarterFixtureTest {

    @Test
    fun massMarketEconomyQ1UsesMatchedOffersAndEmitsReconciledQuarterLedger() {
        val state = controlledWorld()
        val playerCompany = state.companies.getValue(state.playerCompanyId)
        val competitor = state.companies.values.single { it.id != state.playerCompanyId }
        val playerProduct = state.products.getValue(playerCompany.productIds.single())
        val competitorProduct = state.products.getValue(competitor.productIds.single())
        assertEquals(
            MATCHED_CAPACITY_UNITS,
            state.productionCapacityFor(playerCompany.id).totalCapacityUnits
        )
        assertEquals(
            MATCHED_CAPACITY_UNITS,
            state.productionCapacityFor(competitor.id).totalCapacityUnits
        )
        assertEquals(
            Money.fromMajorUnits(PLAYER_OPENING_CASH_MAJOR_UNITS, CurrencyCode.USD),
            playerCompany.cash
        )
        assertEquals(
            Money.fromMajorUnits(COMPETITOR_OPENING_CASH_MAJOR_UNITS, CurrencyCode.USD),
            competitor.cash
        )

        val playerPlan = fixedPlan(state, playerCompany.id, FIXED_OUTPUT_UNITS)
        val competitorPlan = fixedPlan(state, competitor.id, FIXED_OUTPUT_UNITS)
        val marketAfterPlanning = controlledMarket(state)
        val matchedInputs = MatchedQuarterResolutionInputs(
            marketAfterPlanning = marketAfterPlanning,
            demandMultipliersBySegment = MarketSegment.entries.associateWith { 1.0 },
            competitorPlans = mapOf(competitor.id to competitorPlan)
        )

        val resolution = QuarterResolutionEngine.resolveWithMatchedInputs(
            state = state,
            approvedPlan = playerPlan,
            matchedInputs = matchedInputs
        )
        val report = resolution.report
        val playerProductResult = report.products.single()
        val competitorResult = report.competitors.single()
        val nextPlayerProduct = resolution.nextState.products.getValue(playerProduct.id)
        val nextCompetitorProduct = resolution.nextState.products.getValue(competitorProduct.id)
        val economySegment = report.segments.single { it.segment == MarketSegment.ECONOMY }

        val agedState = state.copy(
            products = state.products.mapValues { (_, product) ->
                product.copy(modelAgeQuarters = product.modelAgeQuarters + 1)
            },
            market = marketAfterPlanning
        )
        val agedOffers = listOf(playerProduct.id, competitorProduct.id).map { id ->
            agedState.products.getValue(id)
        }
        val referenceScores = agedOffers.associate { product ->
            product.id to referenceOfferScore(
                product = product,
                brand = agedState.brands.getValue(product.brandId),
                segment = MarketSegment.ECONOMY
            )
        }
        agedOffers.forEach { product ->
            assertEquals(
                "Game offer score must match pinned formula for " + product.id.value,
                referenceScores.getValue(product.id),
                offerAttractiveness(product, agedState, MarketSegment.ECONOMY),
                1e-12
            )
        }

        val expectedAffordability = referenceAffordability(
            rawElasticity = ECONOMY_RAW_PRICE_ELASTICITY,
            averageOfferPrice = playerProduct.listPrice.toMajorUnits(),
            averageBuyerBudget = ECONOMY_BUYER_BUDGET_MAJOR_UNITS.toDouble()
        )
        val referenceTruncatedDemand = (
            ECONOMY_POTENTIAL_BUYERS.toDouble() * expectedAffordability
        ).toInt().toLong()
        assertTrue(
            "Game rounded Q1 demand should be within one buyer of reference truncation.",
            abs(economySegment.marketDemandUnits - referenceTruncatedDemand) <= 1L
        )

        val totalScore = referenceScores.values.sum()
        listOf(playerProduct, competitorProduct).forEach { product ->
            val allocated = if (product.id == playerProduct.id) {
                playerProductResult.demandUnits
            } else {
                economySegment.marketDemandUnits - playerProductResult.demandUnits
            }
            val expectedAllocation = economySegment.marketDemandUnits *
                referenceScores.getValue(product.id) / totalScore
            assertTrue(
                "Integer allocation for " + product.id.value + " must be within one buyer.",
                abs(allocated.toDouble() - expectedAllocation) <= 1.0
            )
        }

        assertEquals(2, agedOffers.size)
        assertEquals(
            ECONOMY_POTENTIAL_BUYERS,
            marketAfterPlanning.segments.getValue(MarketSegment.ECONOMY).potentialBuyers
        )
        assertEquals(FIXED_OUTPUT_UNITS, playerProductResult.producedUnits)
        assertEquals(FIXED_OUTPUT_UNITS, competitorResult.unitsProduced)
        val competitorUnitsSold = competitorResult.unitsSold
        assertEquals(
            economySegment.marketDemandUnits,
            playerProductResult.unitsSold + competitorUnitsSold
        )
        assertEquals(
            playerProductResult.producedUnits - playerProductResult.unitsSold,
            playerProductResult.closingInventoryUnits
        )
        assertEquals(
            FIXED_OUTPUT_UNITS - competitorUnitsSold,
            nextCompetitorProduct.inventoryUnits
        )
        assertTrue("The controlled fixture must create player stock.", playerProductResult.closingInventoryUnits > 0L)
        assertTrue("The controlled fixture must create competitor stock.", nextCompetitorProduct.inventoryUnits > 0L)

        val expectedPlayerProductionCost = playerProduct.unitProductionCost * FIXED_OUTPUT_UNITS
        val expectedPlayerCogs = expectedPlayerProductionCost.proportionalShare(
            playerProductResult.unitsSold,
            FIXED_OUTPUT_UNITS
        )
        assertEquals(expectedPlayerProductionCost, playerProductResult.productionCashCost)
        assertEquals(expectedPlayerCogs, playerProductResult.costOfGoodsSold)
        assertEquals(playerProduct.listPrice * playerProductResult.unitsSold, playerProductResult.revenue)
        assertEquals(
            playerProductResult.openingInventoryBookValue +
                playerProductResult.productionCashCost -
                playerProductResult.costOfGoodsSold -
                playerProductResult.inventoryWriteDown,
            playerProductResult.closingInventoryBookValue
        )
        assertEquals(playerProductResult.closingInventoryUnits, nextPlayerProduct.inventoryUnits)
        assertEquals(playerProductResult.closingInventoryBookValue, nextPlayerProduct.inventoryBookValue)
        assertTrue(playerProductResult.productionCashCost > playerProductResult.costOfGoodsSold)

        val expectedCompetitorProductionCost = competitorProduct.unitProductionCost * FIXED_OUTPUT_UNITS
        val expectedCompetitorCogs = expectedCompetitorProductionCost.proportionalShare(
            competitorUnitsSold,
            FIXED_OUTPUT_UNITS
        )
        val competitorInventoryAfterCogs = expectedCompetitorProductionCost - expectedCompetitorCogs
        val expectedCompetitorWriteDown = competitorInventoryAfterCogs.scaleByBasisPoints(40L)
        assertEquals(
            competitorInventoryAfterCogs - expectedCompetitorWriteDown,
            nextCompetitorProduct.inventoryBookValue
        )

        val inventoryValueBeforeWriteDown = expectedPlayerProductionCost - expectedPlayerCogs
        val expectedStorageCosts = inventoryValueBeforeWriteDown.scaleByBasisPoints(80L)
        val expectedObsolescenceCosts = inventoryValueBeforeWriteDown.scaleByBasisPoints(40L)
        assertEquals(expectedStorageCosts, report.storageCosts)
        assertEquals(expectedObsolescenceCosts, report.obsolescenceCosts)
        assertEquals(Money.zero(CurrencyCode.USD), report.marketingSpend)
        assertEquals(Money.zero(CurrencyCode.USD), report.marketResearchSpend)
        assertEquals(Money.zero(CurrencyCode.USD), report.researchAndDevelopmentSpend)
        assertEquals(Money.zero(CurrencyCode.USD), report.interestExpense)
        assertEquals(Money.zero(CurrencyCode.USD), report.loanPrincipalRepaid)

        val expectedOperatingProfit = report.revenue - report.costOfGoodsSold -
            report.fixedOperatingCosts - report.marketingSpend - report.marketResearchSpend -
            report.interestExpense - report.storageCosts - report.obsolescenceCosts
        assertEquals(expectedOperatingProfit, report.operatingProfit)
        val expectedFixedCosts = Money.fromMajorUnits(
            BASE_FIXED_OVERHEAD_MAJOR_UNITS +
                MATCHED_CAPACITY_UNITS * FIXED_COST_PER_CAPACITY_UNIT,
            CurrencyCode.USD
        ).scaleByFactor(ECONOMY_FIXED_OVERHEAD_MULTIPLIER)
        assertEquals(expectedFixedCosts, report.fixedOperatingCosts)
        assertEquals(Money.fromMajorUnits(COMPETITOR_OPENING_CASH_MAJOR_UNITS, CurrencyCode.USD),
            competitorResult.openingCash)
        val expectedNetCashFlow = report.revenue - report.productionCashSpend -
            report.fixedOperatingCosts - report.marketingSpend - report.marketResearchSpend -
            report.researchAndDevelopmentSpend - report.interestExpense -
            report.loanPrincipalRepaid - report.storageCosts
        assertEquals(expectedNetCashFlow, report.netCashFlow)
        assertEquals(report.openingCash + report.netCashFlow, report.closingCash)
        assertEquals(report.unitsProduced - report.unitsSold, report.endingInventoryUnits)
        assertEquals(state.randomState, resolution.nextState.randomState)

        val prototypeStyleComparableOperatingResult = report.revenue -
            report.productionCashSpend - report.fixedOperatingCosts -
            report.marketingSpend - report.marketResearchSpend -
            report.researchAndDevelopmentSpend - report.interestExpense -
            report.storageCosts - report.obsolescenceCosts
        assertEquals(-1_643_262_741L, prototypeStyleComparableOperatingResult.minorUnits)

        println(
            "MATCHED_Q1|referenceCommit=" + REFERENCE_COMMIT +
                "|gameQuarter=" + report.period.year + "Q" + report.period.quarter +
                "|profile=MASS_MARKET|segment=ECONOMY|companies=2|potentialBuyers=" +
                ECONOMY_POTENTIAL_BUYERS + "|buyerBudget=" + ECONOMY_BUYER_BUDGET_MAJOR_UNITS +
                "|price=" + playerProductResult.listPrice.toMajorUnits() +
                "|rawElasticity=" + ECONOMY_RAW_PRICE_ELASTICITY +
                "|affordability=" + expectedAffordability +
                "|marketDemand=" + economySegment.marketDemandUnits +
                "|capacityPerCompany=" + MATCHED_CAPACITY_UNITS +
                "|playerOpeningCash=" + PLAYER_OPENING_CASH_MAJOR_UNITS +
                "|competitorOpeningCash=" + COMPETITOR_OPENING_CASH_MAJOR_UNITS +
                "|productionPerCompany=" + FIXED_OUTPUT_UNITS +
                "|randomDraws=0|marketMultiplier=1.0"
        )
        println(
            "MATCHED_Q1_PLAYER|company=" + playerCompany.id.value +
                "|offerScore=" + referenceScores.getValue(playerProduct.id) +
                "|allocatedDemand=" + playerProductResult.demandUnits +
                "|produced=" + playerProductResult.producedUnits +
                "|sold=" + playerProductResult.unitsSold +
                "|closingInventory=" + playerProductResult.closingInventoryUnits +
                "|revenueMinor=" + playerProductResult.revenue.minorUnits +
                "|productionCashCostMinor=" + playerProductResult.productionCashCost.minorUnits +
                "|cogsMinor=" + playerProductResult.costOfGoodsSold.minorUnits +
                "|inventoryBookValueMinor=" + playerProductResult.closingInventoryBookValue.minorUnits +
                "|fixedCostsMinor=" + report.fixedOperatingCosts.minorUnits +
                "|storageMinor=" + report.storageCosts.minorUnits +
                "|obsolescenceMinor=" + report.obsolescenceCosts.minorUnits +
                "|marketingMinor=" + report.marketingSpend.minorUnits +
                "|marketResearchMinor=" + report.marketResearchSpend.minorUnits +
                "|rndMinor=" + report.researchAndDevelopmentSpend.minorUnits +
                "|interestMinor=" + report.interestExpense.minorUnits +
                "|loanPrincipalMinor=" + report.loanPrincipalRepaid.minorUnits +
                "|operatingProfitMinor=" + report.operatingProfit.minorUnits +
                "|netCashFlowMinor=" + report.netCashFlow.minorUnits +
                "|prototypeStyleOperatingResultMinor=" + prototypeStyleComparableOperatingResult.minorUnits
        )
        println(
            "MATCHED_Q1_COMPETITOR|company=" + competitor.id.value +
                "|offerScore=" + referenceScores.getValue(competitorProduct.id) +
                "|allocatedDemand=" + (economySegment.marketDemandUnits - playerProductResult.demandUnits) +
                "|produced=" + competitorResult.unitsProduced +
                "|sold=" + competitorUnitsSold +
                "|closingInventory=" + competitorResult.endingInventoryUnits +
                "|revenueMinor=" + competitorResult.revenue.minorUnits +
                "|operatingProfitMinor=" + competitorResult.operatingProfit.minorUnits +
                "|netCashFlowMinor=" + competitorResult.netCashFlow.minorUnits +
                "|inventoryBookValueMinor=" + nextCompetitorProduct.inventoryBookValue.minorUnits
        )
    }

    private fun controlledWorld(): GameState {
        val created = NewGameFactory().create(
            NewGameConfig(
                companyName = "Matched Fixture Motors",
                brandName = "Matched Fixture",
                strategicProfile = StrategicProfile.MASS_MARKET,
                targetSegment = MarketSegment.ECONOMY,
                initialCapitalMajorUnits = 250_000_000L,
                currency = CurrencyCode.USD,
                directorArchetype = null,
                worldSeed = FIXTURE_SEED
            )
        )
        val player = created.companies.getValue(created.playerCompanyId)
        val economyCompetitor = created.companies.values.single {
            it.id != created.playerCompanyId &&
                it.strategicProfile == StrategicProfile.MASS_MARKET
        }
        val companyIds = setOf(player.id, economyCompetitor.id)
        val companies = created.companies.filterKeys { it in companyIds }
        val brandIds = companies.values.flatMap { it.brandIds }.toSet()
        val productIds = companies.values.flatMap { it.productIds }.toSet()
        val facilities = created.factoryFacilities.filterValues { it.companyId in companyIds }
        val facilityIds = facilities.keys
        // Normalize the selected rival's cash and line capacity to an explicit
        // reference-compatible fixture value instead of retaining NewGameFactory
        // AI template defaults.
        val matchedCompanies = companies.mapValues { (companyId, company) ->
            company.copy(
                cash = Money.fromMajorUnits(
                    if (companyId == player.id) PLAYER_OPENING_CASH_MAJOR_UNITS
                    else COMPETITOR_OPENING_CASH_MAJOR_UNITS,
                    CurrencyCode.USD
                ),
                productionCapacityUnitsPerQuarter = MATCHED_CAPACITY_UNITS
            )
        }
        val matchedProductionLines = created.productionLines
            .filterValues { it.facilityId in facilityIds }
            .mapValues { (_, line) ->
                line.copy(
                    capacityUnitsPerQuarter = MATCHED_CAPACITY_UNITS,
                    fixedOperatingCostPerQuarter = Money.fromMajorUnits(
                        MATCHED_CAPACITY_UNITS * FIXED_COST_PER_CAPACITY_UNIT,
                        CurrencyCode.USD
                    )
                )
            }
        val state = created.copy(
            companies = matchedCompanies,
            brands = created.brands.filterKeys { it in brandIds },
            products = created.products.filterKeys { it in productIds },
            factoryFacilities = facilities,
            productionLines = matchedProductionLines,
            contractManufacturingAgreements = emptyMap(),
            vehicleDevelopmentProjects = emptyMap(),
            loanContracts = emptyMap(),
            directorAppointments = emptyList()
        )
        val productsByBrand = state.products.values.associateBy { it.brandId }
        val referenceBrands = state.brands.mapValues { (brandId, brand) ->
            val product = requireNotNull(productsByBrand[brandId])
            val awareness = INITIAL_BRAND_AWARENESS
            val loyalty = MarketSegment.entries.associateWith { segment ->
                if (segment == product.targetSegment) {
                    0.15 + awareness * 0.10
                } else {
                    0.03 + awareness * 0.04
                }
            }
            brand.copy(
                awareness = awareness,
                reputation = 0.48 + product.qualityIndex * 0.22,
                satisfaction = 0.50 + product.qualityIndex * 0.20,
                loyaltyBySegment = loyalty
            )
        }
        val normalized = state.copy(brands = referenceBrands)
        GameStateValidator.requireValid(normalized)
        return normalized
    }

    private fun controlledMarket(state: GameState): MarketState {
        val segments = state.market.segments.mapValues { (segment, current) ->
            if (segment == MarketSegment.ECONOMY) {
                current.copy(
                    potentialBuyers = ECONOMY_POTENTIAL_BUYERS,
                    averageBuyerBudget = Money.fromMajorUnits(
                        ECONOMY_BUYER_BUDGET_MAJOR_UNITS,
                        CurrencyCode.USD
                    ),
                    preferenceIndex = 0.30,
                    priceSensitivity = ECONOMY_RAW_PRICE_ELASTICITY / 2.0
                )
            } else {
                current.copy(potentialBuyers = 0L)
            }
        }
        return state.market.copy(
            macroEconomy = state.market.macroEconomy.copy(
                purchasingPowerIndex = 1.0,
                inputCostIndex = 1.0,
                volatilityIndex = 0.0
            ),
            segments = segments
        )
    }

    private fun fixedPlan(
        state: GameState,
        companyId: CompanyId,
        productionUnits: Long
    ): ApprovedManagementPlan {
        val company = state.companies.getValue(companyId)
        val product = state.products.getValue(company.productIds.single())
        val orders = QuarterOrders(
            productOrders = mapOf(
                product.id to ProductQuarterOrder(
                    plannedListPrice = product.listPrice,
                    targetProductionUnits = productionUnits
                )
            ),
            marketingBudgetsByBrand = company.brandIds.associateWith {
                Money.zero(state.baseCurrency)
            },
            marketResearchLevel = MarketResearchLevel.NONE
        )
        return ApprovedManagementPlan(
            period = state.calendar,
            annualPlan = AnnualManagementPlan(
                year = state.calendar.year,
                strategicFocus = product.targetSegment,
                marketResearchLevel = MarketResearchLevel.NONE,
                annualSpendingLimits = ManagementSpending.zero(state.baseCurrency),
                minimumCashReserve = Money.zero(state.baseCurrency)
            ),
            quarterOrders = orders,
            approval = if (companyId == state.playerCompanyId) {
                ManagementPlanApproval.manual()
            } else {
                ManagementPlanApproval.aiPolicy()
            }
        )
    }

    private fun referenceOfferScore(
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
        return (priceFit * qualityFit * brandFit * ageFit).coerceAtLeast(0.015)
    }

    private fun referenceAffordability(
        rawElasticity: Double,
        averageOfferPrice: Double,
        averageBuyerBudget: Double
    ): Double {
        val exponent = (4.0 * rawElasticity * (averageOfferPrice / averageBuyerBudget - 1.0))
            .coerceIn(-30.0, 30.0)
        return (1.0 / (1.0 + exp(exponent))).coerceIn(0.08, 1.0)
    }

    private companion object {
        const val FIXTURE_SEED = 41_101L
        const val FIXED_OUTPUT_UNITS = 1_800L
        const val MATCHED_CAPACITY_UNITS = 8_775L
        const val PLAYER_OPENING_CASH_MAJOR_UNITS = 250_000_000L
        const val COMPETITOR_OPENING_CASH_MAJOR_UNITS = 180_000_000L
        const val BASE_FIXED_OVERHEAD_MAJOR_UNITS = 5_800_000L
        const val FIXED_COST_PER_CAPACITY_UNIT = 165L
        const val ECONOMY_FIXED_OVERHEAD_MULTIPLIER = 0.90
        const val ECONOMY_POTENTIAL_BUYERS = 3_000L
        const val ECONOMY_BUYER_BUDGET_MAJOR_UNITS = 20_000L
        const val ECONOMY_RAW_PRICE_ELASTICITY = 1.75
        const val INITIAL_BRAND_AWARENESS = 0.52
        const val REFERENCE_COMMIT = "fbab5fd0707ba4cb573ff11b1a3005f37b82be22"
    }
}
