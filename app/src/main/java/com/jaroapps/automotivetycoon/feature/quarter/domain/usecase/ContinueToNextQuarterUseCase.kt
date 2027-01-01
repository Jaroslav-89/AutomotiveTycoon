package com.jaroapps.automotivetycoon.feature.quarter.domain.usecase

import com.jaroapps.automotivetycoon.core.domain.model.DirectorAppointmentPolicy
import com.jaroapps.automotivetycoon.core.domain.model.GamePhase
import com.jaroapps.automotivetycoon.core.domain.model.GameStateValidator
import com.jaroapps.automotivetycoon.feature.newgame.domain.repository.GameRepository
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.QuarterReport
import com.jaroapps.automotivetycoon.feature.quarter.domain.repository.QuarterReportRepository

/** Moves from REPORT to the next PLANNING period and applies due director changes. */
class ContinueToNextQuarterUseCase(
    private val gameRepository: GameRepository,
    private val reportRepository: QuarterReportRepository,
    private val initializePlanningSession: InitializeManagementPlanningSessionUseCase
) {
    suspend operator fun invoke(): QuarterReport {
        val game = requireNotNull(gameRepository.currentGame.value) {
            "No active game exists."
        }
        require(game.phase == GamePhase.REPORT) {
            "The next quarter can only start after the current quarter report."
        }
        val playerCompany = requireNotNull(game.companies[game.playerCompanyId]) {
            "Player company does not exist."
        }
        require(playerCompany.status == com.jaroapps.automotivetycoon.core.domain.model.CompanyStatus.ACTIVE) {
            "A company that has become insolvent cannot continue to another quarter."
        }
        val completedReport = reportRepository.reports.value.lastOrNull {
            it.saveId == game.saveId && it.period == game.calendar
        }
        requireNotNull(completedReport) {
            "The current quarter report is missing; the calendar cannot advance."
        }

        val nextPlanningState = DirectorAppointmentPolicy.applyAtQuarterStart(
            game.copy(
                calendar = game.calendar.nextQuarter(),
                phase = GamePhase.PLANNING
            )
        )
        GameStateValidator.requireValid(nextPlanningState)
        gameRepository.save(nextPlanningState)
        initializePlanningSession()
        return completedReport
    }
}
