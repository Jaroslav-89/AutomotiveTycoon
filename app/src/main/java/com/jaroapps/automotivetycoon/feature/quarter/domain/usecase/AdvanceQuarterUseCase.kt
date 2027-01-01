package com.jaroapps.automotivetycoon.feature.quarter.domain.usecase

import com.jaroapps.automotivetycoon.feature.newgame.domain.repository.GameRepository
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.QuarterReport
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.QuarterResolutionEngine
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.ManagementSpending
import com.jaroapps.automotivetycoon.feature.quarter.domain.repository.ManagementPlanningRepository
import com.jaroapps.automotivetycoon.feature.quarter.domain.repository.QuarterReportRepository

/** Resolves the explicitly approved plan and posts the new world state/report. */
class AdvanceQuarterUseCase(
    private val gameRepository: GameRepository,
    private val planningRepository: ManagementPlanningRepository,
    private val reportRepository: QuarterReportRepository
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
        val updatedYearToDate = addActualSpending(
            session.yearToDateSpending,
            resolution.report.actualManagementSpending
        )
        val updatedSession = session.copy(yearToDateSpending = updatedYearToDate)

        // These repositories are in-memory adapters today. The order is kept
        // explicit so a future Room implementation can replace this with one transaction.
        gameRepository.save(resolution.nextState)
        planningRepository.save(updatedSession)
        reportRepository.append(resolution.report)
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
