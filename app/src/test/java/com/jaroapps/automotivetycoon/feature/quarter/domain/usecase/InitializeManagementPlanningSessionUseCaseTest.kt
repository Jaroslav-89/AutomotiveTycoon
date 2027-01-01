package com.jaroapps.automotivetycoon.feature.quarter.domain.usecase

import com.jaroapps.automotivetycoon.core.domain.model.DirectorArchetype
import com.jaroapps.automotivetycoon.core.domain.model.GameCalendar
import com.jaroapps.automotivetycoon.core.domain.model.ManagementProposalResponse
import com.jaroapps.automotivetycoon.core.domain.model.MarketSegment
import com.jaroapps.automotivetycoon.core.domain.model.StrategicProfile
import com.jaroapps.automotivetycoon.feature.newgame.data.InMemoryGameRepository
import com.jaroapps.automotivetycoon.feature.newgame.domain.factory.NewGameFactory
import com.jaroapps.automotivetycoon.feature.newgame.domain.model.NewGameConfig
import com.jaroapps.automotivetycoon.feature.quarter.data.InMemoryManagementPlanningRepository
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.ManagementPlanSource
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InitializeManagementPlanningSessionUseCaseTest {

    @Test
    fun createsAnnualProposalForDirectorAtTheStartOfYear() = runTest {
        val gameRepository = InMemoryGameRepository()
        val planningRepository = InMemoryManagementPlanningRepository()
        gameRepository.save(world(seed = 1L, director = DirectorArchetype.BALANCED))

        val session = InitializeManagementPlanningSessionUseCase(
            gameRepository,
            planningRepository
        )()

        assertNotNull(session)
        assertEquals(ManagementProposalResponse.PENDING, session?.annual?.proposal?.response)
        assertEquals(GameCalendar(2027, 1), session?.period)
        assertNull(session?.annual?.approvedDecisions)
        assertEquals(session, planningRepository.currentSession.value)
    }

    @Test
    fun manualManagementStartsWithoutDirectorProposals() = runTest {
        val gameRepository = InMemoryGameRepository()
        val planningRepository = InMemoryManagementPlanningRepository()
        gameRepository.save(world(seed = 2L, director = null))

        val session = InitializeManagementPlanningSessionUseCase(
            gameRepository,
            planningRepository
        )()

        assertNotNull(session)
        assertNull(session?.annual?.proposal)
        assertNull(session?.quarterly?.proposal)
    }

    @Test
    fun carriesAnnualApprovalForwardAndCreatesNewQuarterProposal() = runTest {
        val gameRepository = InMemoryGameRepository()
        val planningRepository = InMemoryManagementPlanningRepository()
        val review = ReviewManagementProposalUseCase(gameRepository, planningRepository)
        val initialize = InitializeManagementPlanningSessionUseCase(
            gameRepository,
            planningRepository
        )
        val game = world(seed = 3L, director = DirectorArchetype.MARKET_ADAPTER)
        gameRepository.save(game)

        val q1 = requireNotNull(initialize())
        review.acceptAnnual()
        val approvedAnnual = requireNotNull(planningRepository.currentSession.value?.annual?.approvedDecisions)

        gameRepository.save(game.copy(calendar = GameCalendar(2027, 2)))
        val q2 = requireNotNull(initialize())

        assertEquals(q1.annual.proposal?.id, q2.annual.proposal?.id)
        assertEquals(approvedAnnual, q2.annual.approvedDecisions)
        assertEquals(ManagementPlanSource.PLAYER_DIRECTOR_PROPOSAL, q2.annual.source)
        assertEquals(2, q2.quarterly.proposal?.targetQuarter)
        assertEquals(ManagementProposalResponse.PENDING, q2.quarterly.proposal?.response)
        assertNull(q2.quarterly.approvedDecisions)
    }

    @Test
    fun newGameWithSameCalendarDoesNotReusePreviousWorldPlan() = runTest {
        val gameRepository = InMemoryGameRepository()
        val planningRepository = InMemoryManagementPlanningRepository()
        val initialize = InitializeManagementPlanningSessionUseCase(
            gameRepository,
            planningRepository
        )
        val review = ReviewManagementProposalUseCase(gameRepository, planningRepository)
        gameRepository.save(world(seed = 4L, director = DirectorArchetype.FINANCIAL_STEWARD))
        val first = requireNotNull(initialize())
        review.acceptAnnual()

        gameRepository.save(world(seed = 5L, director = DirectorArchetype.PRODUCT_VISIONARY))
        val second = requireNotNull(initialize())

        assertTrue(first.gameSaveId != second.gameSaveId)
        assertNull(second.annual.approvedDecisions)
        assertEquals(ManagementProposalResponse.PENDING, second.annual.proposal?.response)
        assertTrue(first.annual.proposal?.id != second.annual.proposal?.id)
    }

    private fun world(seed: Long, director: DirectorArchetype?) = NewGameFactory().create(
        NewGameConfig(
            companyName = "Test Automotive",
            brandName = "Test",
            strategicProfile = StrategicProfile.FAMILY,
            targetSegment = MarketSegment.FAMILY,
            initialCapitalMajorUnits = 250_000_000L,
            directorArchetype = director,
            worldSeed = seed
        )
    )
}
