package com.jaroapps.automotivetycoon.feature.quarter.domain.usecase

import com.jaroapps.automotivetycoon.core.domain.model.GameState
import com.jaroapps.automotivetycoon.feature.newgame.domain.repository.GameRepository
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.DirectorManagementProposalGenerator
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.ManagementDecisionReview
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.ManagementPlanningSession
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.ManagementSpending
import com.jaroapps.automotivetycoon.feature.quarter.domain.repository.ManagementPlanningRepository

/**
 * Creates the planning workspace for the current period. The annual decision
 * is retained across quarters; quarterly proposals are regenerated per period.
 */
class InitializeManagementPlanningSessionUseCase(
    private val gameRepository: GameRepository,
    private val planningRepository: ManagementPlanningRepository
) {
    suspend operator fun invoke(): ManagementPlanningSession? {
        val game = gameRepository.currentGame.value ?: return null
        val previous = planningRepository.currentSession.value
        if (previous != null && previous.gameSaveId == game.saveId && previous.period == game.calendar) {
            return previous
        }

        val isSameSave = previous?.gameSaveId == game.saveId
        val isSameYear = isSameSave && previous?.period?.year == game.calendar.year
        val annualReview = if (isSameYear) {
            requireNotNull(previous).annual
        } else {
            ManagementDecisionReview(
                proposal = if (game.calendar.quarter == 1) {
                    DirectorManagementProposalGenerator.annualProposal(game)
                } else {
                    null
                }
            )
        }
        val yearToDate = if (isSameYear) {
            requireNotNull(previous).yearToDateSpending
        } else {
            ManagementSpending.zero(game.baseCurrency)
        }
        val quarterlyProposal = annualReview.approvedDecisions?.let { annualPlan ->
            DirectorManagementProposalGenerator.quarterlyProposal(
                state = game,
                annualPlan = annualPlan,
                yearToDateSpending = yearToDate
            )
        }
        val session = ManagementPlanningSession(
            gameSaveId = game.saveId,
            period = game.calendar,
            annual = annualReview,
            quarterly = ManagementDecisionReview(proposal = quarterlyProposal),
            yearToDateSpending = yearToDate
        )
        planningRepository.save(session)
        return session
    }
}
