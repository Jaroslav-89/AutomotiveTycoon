package com.jaroapps.automotivetycoon.feature.quarter.domain.usecase

import com.jaroapps.automotivetycoon.core.domain.model.GameState
import com.jaroapps.automotivetycoon.core.domain.model.ManagementProposal
import com.jaroapps.automotivetycoon.feature.newgame.domain.repository.GameRepository
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.AnnualManagementPlan
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.DirectorManagementProposalGenerator
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.ManagementDecisionReview
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.ManagementPlanExecutionResult
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.ManagementPlanExecutor
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.ManagementPlanSource
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.ManagementPlanningSession
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.QuarterOrders
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.QuarterOrdersValidator
import com.jaroapps.automotivetycoon.feature.quarter.domain.repository.ManagementPlanningRepository

/**
 * Applies player review choices to the planning workspace. A proposal only
 * becomes an approved decision after an explicit accept/edit action.
 */
class ReviewManagementProposalUseCase(
    private val gameRepository: GameRepository,
    private val planningRepository: ManagementPlanningRepository
) {
    suspend fun acceptAnnual() {
        val session = requireSession()
        val proposal = requirePending(session.annual.proposal)
        saveAnnualReview(session, proposal.acceptUnchanged(), proposal.proposedDecisions,
            ManagementPlanSource.PLAYER_DIRECTOR_PROPOSAL)
    }

    suspend fun editAnnual(plan: AnnualManagementPlan) {
        val session = requireSession()
        val proposal = requirePending(session.annual.proposal)
        validateAnnualPlan(requireGame(), plan)
        saveAnnualReview(session, proposal.edit(plan), plan, ManagementPlanSource.PLAYER_DIRECTOR_PROPOSAL)
    }

    suspend fun declineAnnual() {
        val session = requireSession()
        val proposal = requirePending(session.annual.proposal)
        planningRepository.save(
            session.copy(
                annual = ManagementDecisionReview(proposal = proposal.decline()),
                quarterly = ManagementDecisionReview()
            )
        )
    }

    suspend fun saveManualAnnual(plan: AnnualManagementPlan) {
        val session = requireSession()
        val game = requireGame()
        validateAnnualPlan(game, plan)
        val declined = session.annual.proposal?.let { proposal ->
            when (proposal.response) {
                com.jaroapps.automotivetycoon.core.domain.model.ManagementProposalResponse.PENDING ->
                    proposal.decline()
                com.jaroapps.automotivetycoon.core.domain.model.ManagementProposalResponse.DECLINED -> proposal
                else -> throw IllegalStateException(
                    "A reviewed director proposal cannot be replaced by a manual plan in the same period."
                )
            }
        }
        val annual = ManagementDecisionReview(
            proposal = declined,
            approvedDecisions = plan,
            source = ManagementPlanSource.PLAYER_MANUAL
        )
        saveAnnualReview(session, annual.proposal, plan, ManagementPlanSource.PLAYER_MANUAL)
    }

    suspend fun acceptQuarterly(): ManagementPlanExecutionResult {
        val session = requireSession()
        val proposal = requirePending(session.quarterly.proposal)
        return saveQuarterlyReview(
            session,
            proposal.acceptUnchanged(),
            proposal.proposedDecisions,
            ManagementPlanSource.PLAYER_DIRECTOR_PROPOSAL
        )
    }

    suspend fun editQuarterly(orders: QuarterOrders): ManagementPlanExecutionResult {
        val session = requireSession()
        val proposal = requirePending(session.quarterly.proposal)
        QuarterOrdersValidator.requireValid(requireGame(), orders)
        return saveQuarterlyReview(
            session,
            proposal.edit(orders),
            orders,
            ManagementPlanSource.PLAYER_DIRECTOR_PROPOSAL
        )
    }

    suspend fun declineQuarterly() {
        val session = requireSession()
        val proposal = requirePending(session.quarterly.proposal)
        planningRepository.save(
            session.copy(quarterly = ManagementDecisionReview(proposal = proposal.decline()))
        )
    }

    suspend fun saveManualQuarterly(orders: QuarterOrders): ManagementPlanExecutionResult {
        val session = requireSession()
        val game = requireGame()
        require(session.annual.approvedDecisions != null) {
            "Approve or create an annual plan before submitting quarterly orders."
        }
        QuarterOrdersValidator.requireValid(game, orders)
        val declined = session.quarterly.proposal?.let { proposal ->
            when (proposal.response) {
                com.jaroapps.automotivetycoon.core.domain.model.ManagementProposalResponse.PENDING ->
                    proposal.decline()
                com.jaroapps.automotivetycoon.core.domain.model.ManagementProposalResponse.DECLINED -> proposal
                else -> throw IllegalStateException(
                    "A reviewed director proposal cannot be replaced by manual orders in the same period."
                )
            }
        }
        return saveQuarterlyReview(
            session,
            declined,
            orders,
            ManagementPlanSource.PLAYER_MANUAL
        )
    }

    private suspend fun saveAnnualReview(
        session: ManagementPlanningSession,
        proposal: ManagementProposal<AnnualManagementPlan>?,
        plan: AnnualManagementPlan,
        source: ManagementPlanSource
    ) {
        val game = requireGame()
        val updatedAnnual = ManagementDecisionReview(
            proposal = proposal,
            approvedDecisions = plan,
            source = source
        )
        val quarterlyProposal = DirectorManagementProposalGenerator.quarterlyProposal(
            state = game,
            annualPlan = plan,
            yearToDateSpending = session.yearToDateSpending
        )
        planningRepository.save(
            session.copy(
                annual = updatedAnnual,
                quarterly = ManagementDecisionReview(proposal = quarterlyProposal)
            )
        )
    }

    private suspend fun saveQuarterlyReview(
        session: ManagementPlanningSession,
        proposal: ManagementProposal<QuarterOrders>?,
        orders: QuarterOrders,
        source: ManagementPlanSource
    ): ManagementPlanExecutionResult {
        val updated = session.copy(
            quarterly = ManagementDecisionReview(
                proposal = proposal,
                approvedDecisions = orders,
                source = source
            )
        )
        val approvedPlan = requireNotNull(updated.approvedPlanOrNull())
        val result = ManagementPlanExecutor.prepareExecution(
            state = requireGame(),
            approvedPlan = approvedPlan,
            yearToDateSpending = updated.yearToDateSpending
        )
        require(result.isExecutable) {
            result.validation.errors.joinToString(separator = "\n") { it.message }
        }
        planningRepository.save(updated)
        return result
    }

    private fun validateAnnualPlan(game: GameState, plan: AnnualManagementPlan) {
        require(plan.year == game.calendar.year) {
            "The annual plan must target the current in-game year."
        }
        require(plan.minimumCashReserve.currency == game.baseCurrency &&
            plan.annualSpendingLimits.marketing.currency == game.baseCurrency &&
            plan.annualSpendingLimits.marketResearch.currency == game.baseCurrency &&
            plan.annualSpendingLimits.researchAndDevelopment.currency == game.baseCurrency &&
            plan.annualSpendingLimits.capitalInvestment.currency == game.baseCurrency
        ) {
            "All annual plan amounts must use the world's base currency."
        }
    }

    private suspend fun requireSession(): ManagementPlanningSession {
        val session = requireNotNull(planningRepository.currentSession.value) {
            "The management planning session has not been initialized."
        }
        val game = requireGame()
        require(session.gameSaveId == game.saveId && session.period == game.calendar) {
            "The management planning session does not match the active game period. Reopen the planning screen."
        }
        return session
    }

    private suspend fun requireGame(): GameState =
        requireNotNull(gameRepository.currentGame.value) {
            "No active game exists."
        }

    private fun <T : Any> requirePending(proposal: ManagementProposal<T>?): ManagementProposal<T> {
        val value = requireNotNull(proposal) { "There is no director proposal to review." }
        require(value.response == com.jaroapps.automotivetycoon.core.domain.model.ManagementProposalResponse.PENDING) {
            "This proposal has already been reviewed."
        }
        return value
    }
}
