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
        assertTrue(first.quarterOrders.marketingBudgetsByBrand.isEmpty())
        assertEquals(MarketResearchLevel.NONE, first.quarterOrders.marketResearchLevel)
        assertTrue(execution.validation.errors.toString(), execution.isExecutable)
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
