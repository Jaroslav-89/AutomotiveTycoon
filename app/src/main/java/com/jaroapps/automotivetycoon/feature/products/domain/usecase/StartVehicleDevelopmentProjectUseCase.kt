package com.jaroapps.automotivetycoon.feature.products.domain.usecase

import com.jaroapps.automotivetycoon.core.domain.model.CompanyStatus
import com.jaroapps.automotivetycoon.core.domain.model.GamePhase
import com.jaroapps.automotivetycoon.core.domain.model.GameState
import com.jaroapps.automotivetycoon.core.domain.model.GameStateValidator
import com.jaroapps.automotivetycoon.core.domain.model.ProductDevelopmentStatus
import com.jaroapps.automotivetycoon.core.domain.model.VehicleDevelopmentProject
import com.jaroapps.automotivetycoon.core.domain.model.VehicleDevelopmentProjectId
import com.jaroapps.automotivetycoon.feature.newgame.domain.repository.GameRepository
import com.jaroapps.automotivetycoon.feature.quarter.domain.repository.ManagementPlanningRepository

/**
 * Starts an R&D programme without charging it immediately. Each quarter-close
 * pays one exact instalment from both available cash and the approved annual
 * R&D envelope; the resolver pauses the project when either is insufficient.
 */
class StartVehicleDevelopmentProjectUseCase(
    private val gameRepository: GameRepository,
    private val planningRepository: ManagementPlanningRepository
) {
    suspend operator fun invoke(project: VehicleDevelopmentProject): GameState {
        val state = requireNotNull(gameRepository.currentGame.value) {
            "No active game exists."
        }
        require(state.phase == GamePhase.PLANNING) {
            "Vehicle development projects can only be started during planning."
        }
        val company = requireNotNull(state.companies[state.playerCompanyId]) {
            "Player company does not exist."
        }
        require(company.status == CompanyStatus.ACTIVE) {
            "An inactive company cannot start a development project."
        }
        require(project.companyId == company.id) {
            "A player can only start development projects for their own company."
        }
        require(project.brandId in company.brandIds) {
            "The selected brand is not owned by the player company."
        }
        require(project.status == ProductDevelopmentStatus.IN_PROGRESS &&
            project.quartersCompleted == 0 &&
            project.amountPaid.isZero()
        ) {
            "A new development project must start without progress or payments."
        }
        require(project.id !in state.vehicleDevelopmentProjects) {
            "A development project with this ID already exists."
        }
        require(project.totalBudget.currency == state.baseCurrency &&
            project.listPrice.currency == state.baseCurrency &&
            project.unitProductionCost.currency == state.baseCurrency
        ) {
            "Development project amounts must use the game world's base currency."
        }
        require(state.products.values.none {
            it.brandId == project.brandId && it.name.equals(project.modelName, ignoreCase = true)
        }) {
            "A model with this name already exists under the selected brand."
        }
        require(state.vehicleDevelopmentProjects.values.none {
            it.companyId == company.id &&
                it.brandId == project.brandId &&
                it.status != ProductDevelopmentStatus.LAUNCHED &&
                it.modelName.equals(project.modelName, ignoreCase = true)
        }) {
            "A development project with this model name is already active."
        }

        val session = requireNotNull(planningRepository.currentSession.value) {
            "The annual management plan has not been initialized."
        }
        require(session.gameSaveId == state.saveId && session.period == state.calendar) {
            "The planning session does not match the active game period."
        }
        val annualPlan = requireNotNull(session.annual.approvedDecisions) {
            "Approve an annual management plan and R&D budget before starting a project."
        }
        val annualRAndDBudget = annualPlan.annualSpendingLimits.researchAndDevelopment
        val spent = session.yearToDateSpending.researchAndDevelopment
        val remainingBudget = (annualRAndDBudget - spent).minorUnits.coerceAtLeast(0L)
        val committedThisQuarter = state.vehicleDevelopmentProjects.values
            .filter {
                it.companyId == company.id &&
                    (it.status == ProductDevelopmentStatus.IN_PROGRESS ||
                        it.status == ProductDevelopmentStatus.PAUSED)
            }
            .fold(0L) { total, active ->
                Math.addExact(total, active.nextInstallment().minorUnits)
            }
        val firstInstallment = project.nextInstallment()
        require(Math.addExact(committedThisQuarter, firstInstallment.minorUnits) <= remainingBudget) {
            "The remaining annual R&D budget cannot cover the next project instalment."
        }
        require(company.cash.minorUnits >= Math.addExact(
            committedThisQuarter, firstInstallment.minorUnits
        )) {
            "The company does not have enough cash to cover current development instalments."
        }

        val updated = state.copy(
            vehicleDevelopmentProjects = state.vehicleDevelopmentProjects +
                (project.id to project)
        )
        GameStateValidator.requireValid(updated)
        gameRepository.save(updated)
        return updated
    }
}
