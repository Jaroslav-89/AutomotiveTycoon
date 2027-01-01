package com.jaroapps.automotivetycoon.feature.products.domain.usecase

import com.jaroapps.automotivetycoon.core.domain.model.CompanyStatus
import com.jaroapps.automotivetycoon.core.domain.model.GamePhase
import com.jaroapps.automotivetycoon.core.domain.model.GameState
import com.jaroapps.automotivetycoon.core.domain.model.GameStateValidator
import com.jaroapps.automotivetycoon.core.domain.model.ProductId
import com.jaroapps.automotivetycoon.core.domain.model.VehicleDevelopmentStatus
import com.jaroapps.automotivetycoon.core.domain.model.VehicleDevelopmentProjectId
import com.jaroapps.automotivetycoon.core.domain.model.VehicleModel
import com.jaroapps.automotivetycoon.core.domain.model.productionCapacityFor
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.DirectorManagementProposalGenerator
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.ManagementDecisionReview
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.ManagementPlanningSession
import com.jaroapps.automotivetycoon.feature.quarter.domain.repository.ManagementPlanningRepository
import com.jaroapps.automotivetycoon.feature.newgame.domain.repository.GameRepository

/** Makes a completed design an active market product; it can receive orders next quarter. */
class LaunchVehicleDevelopmentProjectUseCase(
    private val gameRepository: GameRepository,
    private val planningRepository: ManagementPlanningRepository
) {
    suspend operator fun invoke(projectId: VehicleDevelopmentProjectId): GameState {
        val state = requireNotNull(gameRepository.currentGame.value) {
            "No active game exists."
        }
        require(state.phase == GamePhase.PLANNING) {
            "A new model can only be launched during planning."
        }
        val company = requireNotNull(state.companies[state.playerCompanyId]) {
            "Player company does not exist."
        }
        require(company.status == CompanyStatus.ACTIVE) {
            "An inactive company cannot launch a new model."
        }
        val project = requireNotNull(state.vehicleDevelopmentProjects[projectId]) {
            "The selected development project does not exist."
        }
        val session = requireNotNull(planningRepository.currentSession.value) {
            "The current management planning session has not been initialized."
        }
        require(session.gameSaveId == state.saveId && session.period == state.calendar) {
            "The planning session does not match the active game period."
        }
        require(session.quarterly.approvedDecisions == null) {
            "Current quarter orders are already approved. Launch the model in the next planning period."
        }
        require(project.companyId == company.id) {
            "The player can only launch projects owned by their company."
        }
        require(project.status == VehicleDevelopmentStatus.COMPLETED) {
            "The development project must be completed before launch."
        }
        require(project.brandId in company.brandIds) {
            "The project brand is no longer owned by the player company."
        }

        val productId = ProductId("product-from-${project.id.value}")
        require(productId !in state.products) {
            "A product with this development project ID already exists."
        }
        val quality = requireNotNull(project.resolvedQualityIndex)
        val product = VehicleModel(
            id = productId,
            brandId = project.brandId,
            name = project.modelName,
            targetSegment = project.targetSegment,
            listPrice = project.listPrice,
            unitProductionCost = project.unitProductionCost,
            qualityIndex = quality
        )
        val updatedProject = project.markLaunched(productId)
        val updated = state.copy(
            companies = state.companies + (
                company.id to company.copy(productIds = company.productIds + productId)
            ),
            products = state.products + (productId to product),
            vehicleDevelopmentProjects = state.vehicleDevelopmentProjects +
                (project.id to updatedProject)
        )
        GameStateValidator.requireValid(updated)
        gameRepository.save(updated)

        // If a director recommendation is still pending, refresh the draft so
        // it includes the newly launched model. The player still has to review
        // and approve the refreshed proposal; it is never auto-executed.
        val currentQuarterly = session.quarterly
        if (currentQuarterly.isPending && session.annual.approvedDecisions != null) {
            val refreshedProposal = DirectorManagementProposalGenerator.quarterlyProposal(
                state = updated,
                annualPlan = session.annual.approvedDecisions,
                yearToDateSpending = session.yearToDateSpending
            )
            planningRepository.save(
                session.copy(
                    quarterly = ManagementDecisionReview(proposal = refreshedProposal)
                )
            )
        }
        return updated
    }
}
