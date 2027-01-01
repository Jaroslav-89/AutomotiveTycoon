package com.jaroapps.automotivetycoon.feature.production.domain.usecase

import com.jaroapps.automotivetycoon.core.domain.model.CompanyStatus
import com.jaroapps.automotivetycoon.core.domain.model.ContractManufacturingAgreement
import com.jaroapps.automotivetycoon.core.domain.model.FactoryFacility
import com.jaroapps.automotivetycoon.core.domain.model.FactoryFacilityStatus
import com.jaroapps.automotivetycoon.core.domain.model.FactoryFacilityId
import com.jaroapps.automotivetycoon.core.domain.model.GamePhase
import com.jaroapps.automotivetycoon.core.domain.model.GameState
import com.jaroapps.automotivetycoon.core.domain.model.GameStateValidator
import com.jaroapps.automotivetycoon.core.domain.model.Money
import com.jaroapps.automotivetycoon.core.domain.model.ProductionLine
import com.jaroapps.automotivetycoon.core.domain.model.ProductionLineId
import com.jaroapps.automotivetycoon.core.domain.model.toQuarterOrdinal
import com.jaroapps.automotivetycoon.feature.newgame.domain.repository.GameRepository

/**
 * Starts construction of a company-owned factory and its initial production lines.
 * The investment is paid immediately; the lines become available only after the
 * configured number of quarter resolutions has elapsed.
 */
class BuildFactoryUseCase(
    private val gameRepository: GameRepository
) {
    suspend operator fun invoke(
        facility: FactoryFacility,
        productionLines: List<ProductionLine>,
        constructionInvestment: Money
    ): GameState {
        val state = activePlanningState(gameRepository)
        val company = requireNotNull(state.companies[state.playerCompanyId])
        require(facility.companyId == company.id) {
            "The player can only build facilities for their own company."
        }
        require(facility.status == FactoryFacilityStatus.UNDER_CONSTRUCTION) {
            "A new factory must start in the under-construction state."
        }
        require(state.factoryFacilities[facility.id] == null) {
            "A factory with this ID already exists."
        }
        require(productionLines.isNotEmpty()) {
            "A factory must contain at least one production line."
        }
        require(productionLines.all { it.facilityId == facility.id }) {
            "Every production line must reference the new factory."
        }
        require(productionLines.map { it.id }.distinct().size == productionLines.size) {
            "Production line IDs must be unique."
        }
        require(productionLines.none { it.id in state.productionLines }) {
            "A production line with one of these IDs already exists."
        }
        require(constructionInvestment.currency == state.baseCurrency &&
            !constructionInvestment.isNegative()
        ) {
            "Construction investment must be a non-negative amount in the game currency."
        }
        require(company.cash >= constructionInvestment) {
            "The company does not have enough cash to fund this construction project."
        }

        // Legacy saves may still have the original company-wide capacity but
        // no factory records. Convert that pool into a real operational line
        // before adding the new construction project, so the first build never
        // removes capacity the player already owned.
        val hasExistingFactoryAssets = state.factoryFacilities.values.any {
            it.companyId == company.id
        }
        val legacyFacility = if (!hasExistingFactoryAssets &&
            company.productionCapacityUnitsPerQuarter > 0L
        ) {
            val legacyFactoryId = FactoryFacilityId("legacy-factory-${company.id.value}")
            FactoryFacility(
                id = legacyFactoryId,
                companyId = company.id,
                name = "Existing production site",
                location = "Legacy home market",
                status = FactoryFacilityStatus.OPERATIONAL
            )
        } else {
            null
        }
        val legacyLine = legacyFacility?.let { legacy ->
            ProductionLine(
                id = ProductionLineId("legacy-line-${company.id.value}"),
                facilityId = legacy.id,
                name = "Migrated legacy capacity",
                capacityUnitsPerQuarter = company.productionCapacityUnitsPerQuarter,
                unitCostMultiplierBasisPoints = 10_000L,
                fixedOperatingCostPerQuarter = Money.fromMajorUnits(
                    Math.multiplyExact(company.productionCapacityUnitsPerQuarter, 165L),
                    state.baseCurrency
                )
            )
        }
        val updatedCompany = company.copy(cash = company.cash - constructionInvestment)
        val updated = state.copy(
            companies = state.companies + (company.id to updatedCompany),
            factoryFacilities = state.factoryFacilities +
                (legacyFacility?.let { mapOf(it.id to it) } ?: emptyMap()) +
                (facility.id to facility),
            productionLines = state.productionLines +
                (legacyLine?.let { mapOf(it.id to it) } ?: emptyMap()) +
                productionLines.associateBy { it.id }
        )
        GameStateValidator.requireValid(updated)
        gameRepository.save(updated)
        return updated
    }
}

/** Adds a production line to an already operational player-owned factory. */
class AddProductionLineUseCase(
    private val gameRepository: GameRepository
) {
    suspend operator fun invoke(
        productionLine: ProductionLine,
        investment: Money
    ): GameState {
        val state = activePlanningState(gameRepository)
        val company = requireNotNull(state.companies[state.playerCompanyId])
        val facility = requireNotNull(state.factoryFacilities[productionLine.facilityId]) {
            "The selected factory does not exist."
        }
        require(facility.companyId == company.id) {
            "The player can only expand their own factories."
        }
        require(facility.status == FactoryFacilityStatus.OPERATIONAL) {
            "A production line can only be added to an operational factory."
        }
        require(state.productionLines[productionLine.id] == null) {
            "A production line with this ID already exists."
        }
        require(investment.currency == state.baseCurrency && !investment.isNegative()) {
            "Production-line investment must be a non-negative amount in the game currency."
        }
        require(company.cash >= investment) {
            "The company does not have enough cash to fund this production line."
        }

        val updated = state.copy(
            companies = state.companies + (company.id to company.copy(cash = company.cash - investment)),
            productionLines = state.productionLines + (productionLine.id to productionLine)
        )
        GameStateValidator.requireValid(updated)
        gameRepository.save(updated)
        return updated
    }
}

/**
 * Signs a temporary external manufacturing agreement. The signing fee is paid
 * immediately; the recurring quarterly fee and variable cost premium apply only
 * while the contract is active.
 */
class SignManufacturingContractUseCase(
    private val gameRepository: GameRepository
) {
    suspend operator fun invoke(
        contract: ContractManufacturingAgreement,
        signingFee: Money
    ): GameState {
        val state = activePlanningState(gameRepository)
        val company = requireNotNull(state.companies[state.playerCompanyId])
        require(contract.companyId == company.id) {
            "The player can only sign manufacturing contracts for their own company."
        }
        require(state.contractManufacturingAgreements[contract.id] == null) {
            "A manufacturing contract with this ID already exists."
        }
        require(contract.effectiveFrom.toQuarterOrdinal() >= state.calendar.toQuarterOrdinal()) {
            "A new manufacturing contract cannot start in a past quarter."
        }
        require(contract.quarterlyFee.currency == state.baseCurrency &&
            signingFee.currency == state.baseCurrency && !signingFee.isNegative()
        ) {
            "Contract fees must be non-negative and use the game currency."
        }
        require(company.cash >= signingFee) {
            "The company does not have enough cash to pay the contract signing fee."
        }

        val updated = state.copy(
            companies = state.companies + (company.id to company.copy(cash = company.cash - signingFee)),
            contractManufacturingAgreements = state.contractManufacturingAgreements +
                (contract.id to contract)
        )
        GameStateValidator.requireValid(updated)
        gameRepository.save(updated)
        return updated
    }
}

private fun activePlanningState(gameRepository: GameRepository): GameState {
    val state = requireNotNull(gameRepository.currentGame.value) {
        "No active game exists."
    }
    require(state.phase == GamePhase.PLANNING) {
        "Production assets can only be changed during the planning phase."
    }
    val company = requireNotNull(state.companies[state.playerCompanyId])
    require(company.status == CompanyStatus.ACTIVE) {
        "An inactive or bankrupt company cannot invest in production capacity."
    }
    return state
}
