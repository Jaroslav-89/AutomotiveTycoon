package com.jaroapps.automotivetycoon.feature.quarter.domain.usecase

import com.jaroapps.automotivetycoon.core.domain.model.BrandId
import com.jaroapps.automotivetycoon.core.domain.model.CurrencyCode
import com.jaroapps.automotivetycoon.core.domain.model.DirectorArchetype
import com.jaroapps.automotivetycoon.core.domain.model.GamePhase
import com.jaroapps.automotivetycoon.core.domain.model.MarketSegment
import com.jaroapps.automotivetycoon.core.domain.model.Money
import com.jaroapps.automotivetycoon.core.domain.model.StrategicProfile
import com.jaroapps.automotivetycoon.feature.newgame.data.InMemoryGameRepository
import com.jaroapps.automotivetycoon.feature.newgame.domain.factory.NewGameFactory
import com.jaroapps.automotivetycoon.feature.newgame.domain.model.NewGameConfig
import com.jaroapps.automotivetycoon.feature.quarter.data.InMemoryManagementPlanningRepository
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.AnnualManagementPlan
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.ManagementPlanSource
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.ManagementSpending
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.MarketResearchLevel
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.QuarterOrders
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewManagementProposalUseCaseTest {

    @Test
    fun acceptingDirectorProposalsProducesAValidatedApprovedPlan() = runTest {
        val harness = harness(director = DirectorArchetype.MARKET_ADAPTER)
        harness.initialize()

        harness.review.acceptAnnual()
        val afterAnnual = requireNotNull(harness.planning.currentSession.value)
        assertEquals(
            ManagementPlanSource.PLAYER_DIRECTOR_PROPOSAL,
            afterAnnual.annual.source
        )
        assertNotNull(afterAnnual.quarterly.proposal)
        assertNull(afterAnnual.approvedPlanOrNull())

        val execution = harness.review.acceptQuarterly()
        val finalSession = requireNotNull(harness.planning.currentSession.value)
        val approved = requireNotNull(finalSession.approvedPlanOrNull())

        assertTrue(execution.isExecutable)
        assertEquals(ManagementPlanSource.PLAYER_DIRECTOR_PROPOSAL, approved.approval.annualSource)
        assertEquals(ManagementPlanSource.PLAYER_DIRECTOR_PROPOSAL, approved.approval.quarterlySource)
        assertNotNull(approved.approval.annualProposalId)
        assertNotNull(approved.approval.quarterlyProposalId)
    }

    @Test
    fun editedAnnualAndQuarterlyProposalsRetainModifiedAuditFlags() = runTest {
        val harness = harness(director = DirectorArchetype.MARKET_ADAPTER)
        harness.initialize()
        val annualProposal = requireNotNull(harness.planning.currentSession.value?.annual?.proposal)
        val editedAnnual = annualProposal.proposedDecisions.copy(
            strategicFocus = MarketSegment.SPORT
        )

        harness.review.editAnnual(editedAnnual)
        val quarterlyProposal = requireNotNull(harness.planning.currentSession.value?.quarterly?.proposal)
        val editedQuarterly = quarterlyProposal.proposedDecisions.copy(
            marketResearchLevel = MarketResearchLevel.NONE
        )
        harness.review.editQuarterly(editedQuarterly)

        val approved = requireNotNull(harness.planning.currentSession.value?.approvedPlanOrNull())
        assertTrue(approved.approval.annualModifiedFromProposal)
        assertTrue(approved.approval.quarterlyModifiedFromProposal)
        assertEquals(MarketSegment.SPORT, approved.annualPlan.strategicFocus)
        assertEquals(MarketResearchLevel.NONE, approved.quarterOrders.marketResearchLevel)
    }

    @Test
    fun decliningDirectorProposalAllowsManualReplacementAndKeepsDeclinedHistory() = runTest {
        val harness = harness(director = DirectorArchetype.BALANCED)
        harness.initialize()
        val proposal = requireNotNull(harness.planning.currentSession.value?.annual?.proposal)
        harness.review.declineAnnual()

        val manualPlan = proposal.proposedDecisions.copy(
            strategicFocus = MarketSegment.PREMIUM,
            annualSpendingLimits = ManagementSpending.zero(CurrencyCode.USD),
            minimumCashReserve = Money.zero(CurrencyCode.USD)
        )
        harness.review.saveManualAnnual(manualPlan)
        val session = requireNotNull(harness.planning.currentSession.value)

        assertEquals(
            com.jaroapps.automotivetycoon.core.domain.model.ManagementProposalResponse.DECLINED,
            session.annual.proposal?.response
        )
        assertEquals(ManagementPlanSource.PLAYER_MANUAL, session.annual.source)
        assertEquals(manualPlan, session.annual.approvedDecisions)
        assertNotNull(session.quarterly.proposal)
    }

    @Test
    fun manualCompanyCanApproveBothPlanPartsWithoutDirectorProposals() = runTest {
        val harness = harness(director = null)
        harness.initialize()
        val session = requireNotNull(harness.planning.currentSession.value)
        assertNull(session.annual.proposal)

        val manualAnnual = AnnualManagementPlan(
            year = session.period.year,
            strategicFocus = MarketSegment.FAMILY,
            marketResearchLevel = MarketResearchLevel.NONE,
            annualSpendingLimits = ManagementSpending.zero(CurrencyCode.USD),
            minimumCashReserve = Money.zero(CurrencyCode.USD)
        )
        harness.review.saveManualAnnual(manualAnnual)
        assertNull(harness.planning.currentSession.value?.quarterly?.proposal)

        val manualQuarter = QuarterOrders(
            marketingBudgetsByBrand = mapOf(
                BrandId("player-brand-77") to Money.zero(CurrencyCode.USD)
            ),
            marketResearchLevel = MarketResearchLevel.NONE
        )
        val execution = harness.review.saveManualQuarterly(manualQuarter)
        val approved = requireNotNull(harness.planning.currentSession.value?.approvedPlanOrNull())

        assertTrue(execution.isExecutable)
        assertEquals(ManagementPlanSource.PLAYER_MANUAL, approved.approval.annualSource)
        assertEquals(ManagementPlanSource.PLAYER_MANUAL, approved.approval.quarterlySource)
        assertNull(approved.approval.annualProposalId)
        assertNull(approved.approval.quarterlyProposalId)
    }

    @Test
    fun invalidQuarterOrdersAreNotStoredAsApproved() = runTest {
        val harness = harness(director = DirectorArchetype.BALANCED)
        harness.initialize()
        harness.review.acceptAnnual()
        val before = requireNotNull(harness.planning.currentSession.value)
        val invalid = QuarterOrders(
            marketingBudgetsByBrand = mapOf(
                BrandId("another-company-brand") to Money.fromMajorUnits(100L, CurrencyCode.USD)
            )
        )

        val result = runCatching { harness.review.editQuarterly(invalid) }

        assertTrue(result.isFailure)
        assertEquals(before, harness.planning.currentSession.value)
    }

    private fun harness(director: DirectorArchetype?): Harness {
        val game = NewGameFactory().create(
            NewGameConfig(
                companyName = "Test Automotive",
                brandName = "Test",
                strategicProfile = StrategicProfile.FAMILY,
                targetSegment = MarketSegment.FAMILY,
                initialCapitalMajorUnits = 250_000_000L,
                directorArchetype = director,
                worldSeed = 77L
            )
        )
        val gameRepository = InMemoryGameRepository()
        val planningRepository = InMemoryManagementPlanningRepository()
        return Harness(
            gameRepository = gameRepository,
            planning = planningRepository,
            initialize = InitializeManagementPlanningSessionUseCase(
                gameRepository,
                planningRepository
            ),
            review = ReviewManagementProposalUseCase(
                gameRepository,
                planningRepository
            )
        ).also {
            runTest {
                gameRepository.save(game)
            }
        }
    }

    private data class Harness(
        val gameRepository: InMemoryGameRepository,
        val planning: InMemoryManagementPlanningRepository,
        val initialize: InitializeManagementPlanningSessionUseCase,
        val review: ReviewManagementProposalUseCase
    )
}
