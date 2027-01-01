package com.jaroapps.automotivetycoon.feature.quarter.domain.usecase

import com.jaroapps.automotivetycoon.core.domain.model.DirectorAppointmentPolicy
import com.jaroapps.automotivetycoon.core.domain.model.DirectorArchetype
import com.jaroapps.automotivetycoon.core.domain.model.GameCalendar
import com.jaroapps.automotivetycoon.core.domain.model.GamePhase
import com.jaroapps.automotivetycoon.core.domain.model.ManagementProposalResponse
import com.jaroapps.automotivetycoon.core.domain.model.MarketSegment
import com.jaroapps.automotivetycoon.core.domain.model.StrategicProfile
import com.jaroapps.automotivetycoon.feature.newgame.data.InMemoryGameRepository
import com.jaroapps.automotivetycoon.feature.newgame.domain.factory.NewGameFactory
import com.jaroapps.automotivetycoon.feature.newgame.domain.model.NewGameConfig
import com.jaroapps.automotivetycoon.feature.quarter.data.InMemoryManagementPlanningRepository
import com.jaroapps.automotivetycoon.feature.quarter.data.InMemoryQuarterReportRepository
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.ManagementPlanSource
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QuarterGameCycleUseCaseTest {

    @Test
    fun approvedPlanIsResolvedAndReportIsRecordedExactlyOnce() = runTest {
        val harness = harness()
        harness.initialize()
        harness.review.acceptAnnual()
        harness.review.acceptQuarterly()

        val report = harness.advance()

        assertEquals(GamePhase.REPORT, harness.games.currentGame.value?.phase)
        assertEquals(report, harness.reports.reports.value.single())
        assertEquals(ManagementProposalResponse.ACCEPTED_UNCHANGED,
            harness.planning.currentSession.value?.quarterly?.proposal?.response)
        assertEquals(
            report.actualManagementSpending.marketing,
            harness.planning.currentSession.value?.yearToDateSpending?.marketing
        )
        assertTrue(report.unitsProduced <= report.productionCapacityUnits)
        assertEquals(ManagementPlanSource.PLAYER_DIRECTOR_PROPOSAL,
            harness.planning.currentSession.value?.annual?.source)

        assertTrue(runCatching { harness.advance() }.isFailure)
        assertEquals(1, harness.reports.reports.value.size)
    }

    @Test
    fun continueToNextQuarterCarriesAnnualPlanAndGeneratesNewQuarterProposal() = runTest {
        val harness = harness()
        harness.initialize()
        harness.review.acceptAnnual()
        harness.review.acceptQuarterly()
        val q1Report = harness.advance()
        val annualPlan = harness.planning.currentSession.value?.annual?.approvedDecisions
        val oldDirector = harness.games.currentGame.value!!.companies
            .getValue(harness.games.currentGame.value!!.playerCompanyId).directorId
        val replacement = harness.games.currentGame.value!!.directors.values
            .first { it.archetype == DirectorArchetype.FINANCIAL_STEWARD }.id

        val scheduled = DirectorAppointmentPolicy.scheduleForNextQuarter(
            requireNotNull(harness.games.currentGame.value),
            replacement
        )
        harness.games.save(scheduled)

        val returnedReport = harness.continueToNextQuarter()
        val nextGame = requireNotNull(harness.games.currentGame.value)
        val nextSession = requireNotNull(harness.planning.currentSession.value)

        assertEquals(q1Report, returnedReport)
        assertEquals(GameCalendar(2027, 2), nextGame.calendar)
        assertEquals(GamePhase.PLANNING, nextGame.phase)
        assertEquals(replacement, nextGame.companies.getValue(nextGame.playerCompanyId).directorId)
        assertEquals(annualPlan, nextSession.annual.approvedDecisions)
        assertEquals(ManagementPlanSource.PLAYER_DIRECTOR_PROPOSAL, nextSession.annual.source)
        assertEquals(2, nextSession.quarterly.proposal?.targetQuarter)
        assertEquals(ManagementProposalResponse.PENDING, nextSession.quarterly.proposal?.response)
        assertEquals(oldDirector, scheduled.directorAppointments.last().previousDirectorId)
        assertEquals(replacement, scheduled.directorAppointments.last().newDirectorId)
        assertEquals(q1Report.actualManagementSpending.marketing,
            nextSession.yearToDateSpending.marketing)
    }

    @Test
    fun quarterCannotAdvanceWithoutBothAnnualAndQuarterlyApprovals() = runTest {
        val harness = harness()
        harness.initialize()
        harness.review.acceptAnnual()

        assertTrue(runCatching { harness.advance() }.isFailure)
        assertTrue(harness.reports.reports.value.isEmpty())
        assertEquals(GamePhase.PLANNING, harness.games.currentGame.value?.phase)
    }

    private suspend fun harness(): Harness {
        val game = NewGameFactory().create(
            NewGameConfig(
                companyName = "Northstar Automotive",
                brandName = "Northstar",
                strategicProfile = StrategicProfile.FAMILY,
                targetSegment = MarketSegment.FAMILY,
                initialCapitalMajorUnits = 250_000_000L,
                directorArchetype = DirectorArchetype.BALANCED,
                worldSeed = 45021L
            )
        )
        val games = InMemoryGameRepository()
        val planning = InMemoryManagementPlanningRepository()
        val reports = InMemoryQuarterReportRepository()
        games.save(game)
        val initialize = InitializeManagementPlanningSessionUseCase(games, planning)
        return Harness(
            games = games,
            planning = planning,
            reports = reports,
            initialize = initialize,
            review = ReviewManagementProposalUseCase(games, planning),
            advance = AdvanceQuarterUseCase(
                games, planning, reports,
                object : com.jaroapps.automotivetycoon.feature.quarter.domain.repository.QuarterResolutionPersistenceRepository {
                    override suspend fun commitResolvedQuarter(
                        nextState: com.jaroapps.automotivetycoon.core.domain.model.GameState,
                        updatedSession: com.jaroapps.automotivetycoon.feature.quarter.domain.model.ManagementPlanningSession,
                        report: com.jaroapps.automotivetycoon.feature.quarter.domain.model.QuarterReport
                    ) {
                        games.save(nextState)
                        planning.save(updatedSession)
                        reports.append(report)
                    }
                }
            ),
            continueToNextQuarter = ContinueToNextQuarterUseCase(games, reports, initialize)
        )
    }

    private data class Harness(
        val games: InMemoryGameRepository,
        val planning: InMemoryManagementPlanningRepository,
        val reports: InMemoryQuarterReportRepository,
        val initialize: InitializeManagementPlanningSessionUseCase,
        val review: ReviewManagementProposalUseCase,
        val advance: AdvanceQuarterUseCase,
        val continueToNextQuarter: ContinueToNextQuarterUseCase
    )
}
