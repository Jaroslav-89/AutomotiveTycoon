package com.jaroapps.automotivetycoon.feature.production.domain.usecase

import com.jaroapps.automotivetycoon.core.domain.model.CompanyStatus
import com.jaroapps.automotivetycoon.core.domain.model.FactoryFacilityId
import com.jaroapps.automotivetycoon.core.domain.model.FactoryFacilityStatus
import com.jaroapps.automotivetycoon.core.domain.model.GamePhase
import com.jaroapps.automotivetycoon.core.domain.model.GameState
import com.jaroapps.automotivetycoon.core.domain.model.GameStateValidator
import com.jaroapps.automotivetycoon.core.domain.model.Money
import com.jaroapps.automotivetycoon.core.domain.model.ProductionLine
import com.jaroapps.automotivetycoon.core.domain.model.ProductionLineId
import com.jaroapps.automotivetycoon.core.domain.model.ProductionLineStatus
import com.jaroapps.automotivetycoon.feature.newgame.domain.repository.GameRepository

/**
 * Stops a line or brings it back into service.
 *
 * A stopped line remains an owned asset and can be reactivated. Its fixed
 * operating cost and capacity stop contributing while its status is CLOSED.
 */
class SetProductionLineOperatingStateUseCase(
    private val gameRepository: GameRepository
) {
    suspend operator fun invoke(
        lineId: ProductionLineId,
        active: Boolean,
        recommissioningCost: Money
    ): GameState {
        val (state, company) = activePlayerPlanningState(gameRepository)
        val line = requireNotNull(state.productionLines[lineId]) {
            "The selected production line does not exist."
        }
        val facility = requireNotNull(state.factoryFacilities[line.facilityId]) {
            "The production line's factory does not exist."
        }
        require(facility.companyId == company.id) {
            "The player can only operate their own production lines."
        }
        require(facility.status == FactoryFacilityStatus.OPERATIONAL) {
            "A line can only be operated while its factory is operational."
        }
        require(recommissioningCost.currency == state.baseCurrency &&
            !recommissioningCost.isNegative()
        ) {
            "Recommissioning cost must be non-negative and use the game currency."
        }
        require((line.status == ProductionLineStatus.ACTIVE) != active) {
            "The production line is already in the requested operating state."
        }
        if (active) {
            require(company.cash >= recommissioningCost) {
                "The company does not have enough cash to recommission this line."
            }
        }

        val updated = state.copy(
            companies = if (active) {
                state.companies + (company.id to company.copy(cash = company.cash - recommissioningCost))
            } else {
                state.companies
            },
            productionLines = state.productionLines + (
                lineId to line.copy(
                    status = if (active) ProductionLineStatus.ACTIVE else ProductionLineStatus.CLOSED
                )
            )
        )
        GameStateValidator.requireValid(updated)
        gameRepository.save(updated)
        return updated
    }
}

/**
 * Mothballs an operational site or reopens a mothballed one.
 * Reopening incurs the explicitly quoted recommissioning cost.
 */
class SetFactoryFacilityOperatingStateUseCase(
    private val gameRepository: GameRepository
) {
    suspend operator fun invoke(
        facilityId: FactoryFacilityId,
        operational: Boolean,
        recommissioningCost: Money
    ): GameState {
        val (state, company) = activePlayerPlanningState(gameRepository)
        val facility = requireNotNull(state.factoryFacilities[facilityId]) {
            "The selected factory does not exist."
        }
        require(facility.companyId == company.id) {
            "The player can only operate their own factories."
        }
        require(facility.status != FactoryFacilityStatus.UNDER_CONSTRUCTION) {
            "A factory under construction cannot be mothballed or reopened."
        }
        require(recommissioningCost.currency == state.baseCurrency &&
            !recommissioningCost.isNegative()
        ) {
            "Recommissioning cost must be non-negative and use the game currency."
        }
        require((facility.status == FactoryFacilityStatus.OPERATIONAL) != operational) {
            "The factory is already in the requested operating state."
        }
        if (operational) {
            require(company.cash >= recommissioningCost) {
                "The company does not have enough cash to reopen this factory."
            }
        }

        val updated = state.copy(
            companies = if (operational) {
                state.companies + (company.id to company.copy(cash = company.cash - recommissioningCost))
            } else {
                state.companies
            },
            factoryFacilities = state.factoryFacilities + (
                facilityId to facility.copy(
                    status = if (operational) FactoryFacilityStatus.OPERATIONAL else FactoryFacilityStatus.CLOSED
                )
            )
        )
        GameStateValidator.requireValid(updated)
        gameRepository.save(updated)
        return updated
    }
}

/**
 * Applies an immediate planning-phase modernization to an owned active line.
 *
 * The user supplies the investment and recurring-cost quote. Construction lead
 * time is not represented by the current shared production contracts; this
 * use case therefore changes the line for the next quarter settlement.
 */
class UpgradeProductionLineUseCase(
    private val gameRepository: GameRepository
) {
    suspend operator fun invoke(
        lineId: ProductionLineId,
        addedCapacityUnits: Long,
        unitCostReductionBasisPoints: Long,
        investment: Money,
        additionalFixedOperatingCostPerQuarter: Money
    ): GameState {
        val (state, company) = activePlayerPlanningState(gameRepository)
        val line = requireNotNull(state.productionLines[lineId]) {
            "The selected production line does not exist."
        }
        val facility = requireNotNull(state.factoryFacilities[line.facilityId]) {
            "The production line's factory does not exist."
        }
        require(facility.companyId == company.id) {
            "The player can only modernize their own production lines."
        }
        require(facility.status == FactoryFacilityStatus.OPERATIONAL &&
            line.status == ProductionLineStatus.ACTIVE
        ) {
            "Only an active line at an operational factory can be modernized."
        }
        require(addedCapacityUnits >= 0L && unitCostReductionBasisPoints >= 0L) {
            "Capacity and efficiency improvements cannot be negative."
        }
        require(addedCapacityUnits > 0L || unitCostReductionBasisPoints > 0L) {
            "A modernization must add capacity or improve unit-cost efficiency."
        }
        require(investment.currency == state.baseCurrency &&
            investment.minorUnits > 0L
        ) {
            "Modernization investment must be positive and use the game currency."
        }
        require(additionalFixedOperatingCostPerQuarter.currency == state.baseCurrency &&
            !additionalFixedOperatingCostPerQuarter.isNegative()
        ) {
            "Additional recurring costs must be non-negative and use the game currency."
        }
        val improvedMultiplier = line.unitCostMultiplierBasisPoints - unitCostReductionBasisPoints
        require(improvedMultiplier in 1_000L..line.unitCostMultiplierBasisPoints) {
            "The efficiency improvement would put the line outside its supported cost multiplier."
        }
        require(company.cash >= investment) {
            "The company does not have enough cash to fund this modernization."
        }

        val modernizedLine = line.copy(
            capacityUnitsPerQuarter = Math.addExact(line.capacityUnitsPerQuarter, addedCapacityUnits),
            unitCostMultiplierBasisPoints = improvedMultiplier,
            fixedOperatingCostPerQuarter = line.fixedOperatingCostPerQuarter +
                additionalFixedOperatingCostPerQuarter
        )
        val updated = state.copy(
            companies = state.companies + (company.id to company.copy(cash = company.cash - investment)),
            productionLines = state.productionLines + (lineId to modernizedLine)
        )
        GameStateValidator.requireValid(updated)
        gameRepository.save(updated)
        return updated
    }
}

/**
 * Sells a mothballed line for a negotiated price and removes its capacity.
 * No automatic appraisal is implied: sale proceeds are provided by the caller.
 */
class SellProductionLineUseCase(
    private val gameRepository: GameRepository
) {
    suspend operator fun invoke(
        lineId: ProductionLineId,
        saleProceeds: Money
    ): GameState {
        val (state, company) = activePlayerPlanningState(gameRepository)
        val line = requireNotNull(state.productionLines[lineId]) {
            "The selected production line does not exist."
        }
        val facility = requireNotNull(state.factoryFacilities[line.facilityId]) {
            "The production line's factory does not exist."
        }
        require(facility.companyId == company.id) {
            "The player can only sell their own production lines."
        }
        require(line.status == ProductionLineStatus.CLOSED) {
            "Stop the production line before selling it."
        }
        require(saleProceeds.currency == state.baseCurrency && !saleProceeds.isNegative()) {
            "Sale proceeds must be non-negative and use the game currency."
        }

        val updated = state.copy(
            companies = state.companies + (company.id to company.copy(cash = company.cash + saleProceeds)),
            productionLines = state.productionLines - lineId
        )
        GameStateValidator.requireValid(updated)
        gameRepository.save(updated)
        return updated
    }
}

/** Sells a mothballed site and all its lines as one asset package. */
class SellFactoryFacilityUseCase(
    private val gameRepository: GameRepository
) {
    suspend operator fun invoke(
        facilityId: FactoryFacilityId,
        saleProceeds: Money
    ): GameState {
        val (state, company) = activePlayerPlanningState(gameRepository)
        val facility = requireNotNull(state.factoryFacilities[facilityId]) {
            "The selected factory does not exist."
        }
        require(facility.companyId == company.id) {
            "The player can only sell their own factories."
        }
        require(facility.status == FactoryFacilityStatus.CLOSED) {
            "Mothball the factory before selling it."
        }
        require(saleProceeds.currency == state.baseCurrency && !saleProceeds.isNegative()) {
            "Sale proceeds must be non-negative and use the game currency."
        }
        val lineIds = state.productionLines.values
            .filter { it.facilityId == facilityId }
            .map { it.id }

        // Legacy capacity is only a compatibility fallback for worlds without
        // factory records. Clear it when this sale removes the company's final
        // factory, otherwise productionCapacityFor() would resurrect that capacity.
        val hasOtherFactories = state.factoryFacilities.values.any {
            it.companyId == company.id && it.id != facilityId
        }
        val updatedCompany = company.copy(
            cash = company.cash + saleProceeds,
            productionCapacityUnitsPerQuarter = if (hasOtherFactories) {
                company.productionCapacityUnitsPerQuarter
            } else {
                0L
            }
        )
        val updated = state.copy(
            companies = state.companies + (company.id to updatedCompany),
            factoryFacilities = state.factoryFacilities - facilityId,
            productionLines = state.productionLines - lineIds.toSet()
        )
        GameStateValidator.requireValid(updated)
        gameRepository.save(updated)
        return updated
    }
}

private fun activePlayerPlanningState(
    gameRepository: GameRepository
): Pair<GameState, com.jaroapps.automotivetycoon.core.domain.model.Company> {
    val state = requireNotNull(gameRepository.currentGame.value) {
        "No active game exists."
    }
    require(state.phase == GamePhase.PLANNING) {
        "Production assets can only be changed during the planning phase."
    }
    val company = requireNotNull(state.companies[state.playerCompanyId]) {
        "The player company does not exist."
    }
    require(company.status == CompanyStatus.ACTIVE) {
        "An inactive or bankrupt company cannot manage production assets."
    }
    return state to company
}
