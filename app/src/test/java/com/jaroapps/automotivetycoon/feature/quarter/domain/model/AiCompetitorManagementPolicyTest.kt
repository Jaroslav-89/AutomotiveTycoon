package com.jaroapps.automotivetycoon.feature.quarter.domain.model

import com.jaroapps.automotivetycoon.core.domain.model.*
import com.jaroapps.automotivetycoon.feature.newgame.domain.factory.NewGameFactory
import com.jaroapps.automotivetycoon.feature.newgame.domain.model.NewGameConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiCompetitorManagementPolicyTest {

    @Test
    fun createsDeterministicCompanyScopedPlanThatUsesSharedExecutor() {
        val state = world()
        val competitor = state.companies.values.first { it.id != state.playerCompanyId }
        val first = AiCompetitorManagementPolicy.approvedPlan(state, competitor.id)
        val second = AiCompetitorManagementPolicy.approvedPlan(state, competitor.id)
        val execution = ManagementPlanExecutor.prepareExecution(
            state = state,
            approvedPlan = first,
            yearToDateSpending = ManagementSpending.zero(state.baseCurrency),
            companyId = competitor.id
        )

        assertEquals(first, second)
        assertEquals(ManagementPlanSource.AI_POLICY, first.approval.annualSource)
        assertEquals(ManagementPlanSource.AI_POLICY, first.approval.quarterlySource)
        assertEquals(competitor.productIds, first.quarterOrders.productOrders.keys)
        assertEquals(competitor.brandIds, first.quarterOrders.marketingBudgetsByBrand.keys)
        assertTrue(first.quarterOrders.marketingBudgetsByBrand.values.any { it.minorUnits > 0L })
        assertEquals(competitor.strategicProfile, competitorProfileFor(first, competitor))
        assertTrue(execution.validation.errors.toString(), execution.isExecutable)
    }

    @Test
    fun strategicProfilesProduceDistinctPricesResearchAndMarketingChoices() {
        val state = world()
        val competitors = state.companies.values
            .filter { it.id != state.playerCompanyId }
            .sortedBy { it.strategicProfile.name }
        val plans = competitors.map { company ->
            company to AiCompetitorManagementPolicy.approvedPlan(state, company.id)
        }

        assertEquals(4, plans.size)
        assertEquals(4, plans.map { (_, plan) ->
            val productOrder = plan.quarterOrders.productOrders.values.single()
            productOrder.plannedListPrice.minorUnits
        }.distinct().size)
        assertEquals(
            setOf(MarketResearchLevel.BASIC, MarketResearchLevel.ADVANCED, MarketResearchLevel.PREMIUM),
            plans.map { it.second.quarterOrders.marketResearchLevel }.toSet()
        )
        assertTrue(plans.all { (_, plan) ->
            plan.quarterOrders.marketingBudgetsByBrand.values.sumOf { it.minorUnits } > 0L
        })
        assertTrue(plans.map { (_, plan) ->
            plan.quarterOrders.marketingBudgetsByBrand.values.sumOf { it.minorUnits }
        }.distinct().size > 1)
    }

    @Test
    fun productionFallsWhenInventoryAlreadyCoversExpectedDemand() {
        val state = world()
        val competitor = state.companies.values.first { it.id != state.playerCompanyId }
        val product = state.products.getValue(competitor.productIds.single())
        val baseline = AiCompetitorManagementPolicy.approvedPlan(state, competitor.id)
        val baselineTarget = baseline.quarterOrders.productOrders.getValue(product.id).targetProductionUnits

        val stockedProduct = product.copy(inventoryUnits = 1_000_000L)
        val stockedState = state.copy(products = state.products + (product.id to stockedProduct))
        val stockedPlan = AiCompetitorManagementPolicy.approvedPlan(stockedState, competitor.id)

        assertTrue("Fresh-start demand should create a non-zero production target", baselineTarget > 0L)
        assertEquals(0L, stockedPlan.quarterOrders.productOrders.getValue(product.id).targetProductionUnits)
    }

    @Test
    fun competitorResearchAndMarketingScaleDownWhenCashIsLow() {
        val state = world()
        val competitor = state.companies.values.first { it.id != state.playerCompanyId }
        val cashConstrained = competitor.copy(
            cash = Money.fromMajorUnits(100_000L, state.baseCurrency)
        )
        val constrainedState = state.copy(
            companies = state.companies + (competitor.id to cashConstrained)
        )

        val plan = AiCompetitorManagementPolicy.approvedPlan(constrainedState, competitor.id)
        val execution = ManagementPlanExecutor.prepareExecution(
            state = constrainedState,
            approvedPlan = plan,
            yearToDateSpending = ManagementSpending.zero(state.baseCurrency),
            companyId = competitor.id
        )
        val totalSpend = plan.quarterOrders.plannedSpending(state.baseCurrency)

        assertEquals(MarketResearchLevel.NONE, plan.quarterOrders.marketResearchLevel)
        assertTrue(totalSpend.marketing.minorUnits + totalSpend.marketResearch.minorUnits <= cashConstrained.cash.minorUnits / 50L)
        assertTrue(execution.validation.errors.toString(), execution.isExecutable)
    }

    @Test
    fun zeroSegmentDemandStopsNewProductionInsteadOfBuildingUnwantedStock() {
        val state = world()
        val competitor = state.companies.values.first { it.id != state.playerCompanyId }
        val product = state.products.getValue(competitor.productIds.single())
        val segment = state.market.segments.getValue(product.targetSegment)
        val noBuyersState = state.copy(
            market = state.market.copy(
                segments = state.market.segments + (
                    product.targetSegment to segment.copy(potentialBuyers = 0L)
                )
            )
        )

        val plan = AiCompetitorManagementPolicy.approvedPlan(noBuyersState, competitor.id)

        assertEquals(0L, plan.quarterOrders.productOrders.getValue(product.id).targetProductionUnits)
    }

    @Test
    fun rejectsPlayerCompanyAndNonPlanningStates() {
        val state = world()
        assertTrue(runCatching {
            AiCompetitorManagementPolicy.approvedPlan(state, state.playerCompanyId)
        }.isFailure)
        val competitor = state.companies.values.first { it.id != state.playerCompanyId }
        assertTrue(runCatching {
            AiCompetitorManagementPolicy.approvedPlan(state.copy(phase = GamePhase.REPORT), competitor.id)
        }.isFailure)
    }

    @Test
    fun scopedValidatorRejectsOrdersForAnotherCompanyAssets() {
        val state = world()
        val competitor = state.companies.values.first { it.id != state.playerCompanyId }
        val validPlan = AiCompetitorManagementPolicy.approvedPlan(state, competitor.id)
        val playerProductId = state.companies.getValue(state.playerCompanyId).productIds.single()
        val playerProduct = state.products.getValue(playerProductId)
        val invalidOrders = validPlan.quarterOrders.copy(
            productOrders = mapOf(
                playerProductId to ProductQuarterOrder(
                    plannedListPrice = playerProduct.listPrice,
                    targetProductionUnits = 100L
                )
            )
        )
        val invalidPlan = validPlan.copy(quarterOrders = invalidOrders)
        val result = ManagementPlanExecutor.prepareExecution(
            state = state,
            approvedPlan = invalidPlan,
            companyId = competitor.id
        )

        assertFalse(result.isExecutable)
        assertTrue(result.validation.errors.any {
            it.code == ManagementPlanIssueCode.INVALID_QUARTER_ORDERS
        })
    }

    private fun competitorProfileFor(
        plan: ApprovedManagementPlan,
        company: Company
    ): StrategicProfile = company.strategicProfile

    private fun world() = NewGameFactory().create(
        NewGameConfig(
            companyName = "Player Motors",
            brandName = "Player",
            strategicProfile = StrategicProfile.FAMILY,
            targetSegment = MarketSegment.FAMILY,
            initialCapitalMajorUnits = 250_000_000L,
            directorArchetype = DirectorArchetype.BALANCED,
            worldSeed = 8401L
        )
    )
}
