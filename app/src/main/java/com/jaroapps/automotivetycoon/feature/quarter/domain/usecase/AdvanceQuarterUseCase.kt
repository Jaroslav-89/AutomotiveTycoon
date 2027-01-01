package com.jaroapps.automotivetycoon.feature.quarter.domain.usecase

import com.jaroapps.automotivetycoon.feature.newgame.domain.repository.GameRepository
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.QuarterReport
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.QuarterResolutionEngine
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.ManagementSpending
import com.jaroapps.automotivetycoon.feature.quarter.domain.repository.ManagementPlanningRepository
import com.jaroapps.automotivetycoon.feature.quarter.domain.repository.QuarterReportRepository
import com.jaroapps.automotivetycoon.feature.quarter.domain.repository.QuarterResolutionPersistenceRepository

/** Resolves the explicitly approved plan and atomically posts state, session and report. */
class AdvanceQuarterUseCase(
    private val gameRepository: GameRepository,
    private val planningRepository: ManagementPlanningRepository,
    private val reportRepository: QuarterReportRepository,
    private val quarterPersistence: QuarterResolutionPersistenceRepository
) {
    suspend operator fun invoke(): QuarterReport {
        val game = requireNotNull(gameRepository.currentGame.value) {
            "No active game exists."
        }
        val session = requireNotNull(planningRepository.currentSession.value) {
            "The management planning session has not been initialized."
        }
        require(session.gameSaveId == game.saveId && session.period == game.calendar) {
            "The planning session does not match the active game period."
        }
        require(reportRepository.reports.value.none {
            it.saveId == game.saveId && it.period == game.calendar
        }) {
            "This game period already has a resolved quarter report."
        }
        val approvedPlan = requireNotNull(session.approvedPlanOrNull()) {
            "Approve both the annual plan and quarterly orders before resolving the quarter."
        }

        val resolution = QuarterResolutionEngine.resolve(
            state = game,
            approvedPlan = approvedPlan,
            yearToDateSpending = session.yearToDateSpending
        )
        val updatedSession = session.copy(
            yearToDateSpending = addActualSpending(
                session.yearToDateSpending,
                resolution.report.actualManagementSpending
            )
        )

        quarterPersistence.commitResolvedQuarter(
            nextState = resolution.nextState,
            updatedSession = updatedSession,
            report = resolution.report
        )
        return resolution.report
    }

    private fun addActualSpending(
        previous: ManagementSpending,
        actual: ManagementSpending
    ) = ManagementSpending(
        marketing = previous.marketing + actual.marketing,
        marketResearch = previous.marketResearch + actual.marketResearch,
        researchAndDevelopment = previous.researchAndDevelopment + actual.researchAndDevelopment,
        capitalInvestment = previous.capitalInvestment + actual.capitalInvestment
    )
}
