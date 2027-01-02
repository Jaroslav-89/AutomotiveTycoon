package com.jaroapps.automotivetycoon.feature.quarter.domain.model

import com.jaroapps.automotivetycoon.core.domain.model.CompanyId
import com.jaroapps.automotivetycoon.core.domain.model.CompanyStatus
import com.jaroapps.automotivetycoon.core.domain.model.ContractManufacturingAgreement
import com.jaroapps.automotivetycoon.core.domain.model.FactoryFacility
import com.jaroapps.automotivetycoon.core.domain.model.FactoryFacilityId
import com.jaroapps.automotivetycoon.core.domain.model.FactoryFacilityStatus
import com.jaroapps.automotivetycoon.core.domain.model.GamePhase
import com.jaroapps.automotivetycoon.core.domain.model.GameState
import com.jaroapps.automotivetycoon.core.domain.model.ManufacturingContractId
import com.jaroapps.automotivetycoon.core.domain.model.Money
import com.jaroapps.automotivetycoon.core.domain.model.ProductionLine
import com.jaroapps.automotivetycoon.core.domain.model.ProductionLineId
import com.jaroapps.automotivetycoon.core.domain.model.productionCapacityFor
import com.jaroapps.automotivetycoon.core.domain.model.toQuarterOrdinal

/**
 * Deterministic production-capacity investment decisions for AI competitors.
 *
 * The policy uses the same no-surprise demand and stock projection as AI orders.
 * A modest deficit is covered by a permanent line, a medium temporary gap by a
 * short contract, and a large/recurrent gap by an owned factory. Cash reserves
 * include baseline overhead plus the incremental fixed commitment.
 */
object AiFactoryInvestmentPolicy {
    const val LINE_CAPACITY_UNITS = 1_200L
    const val FACTORY_CAPACITY_UNITS = 2_500L
    const val CONTRACT_CAPACITY_UNITS = 3_000L
    const val MAX_OWNED_FACTORIES = 3

    fun investmentDecision(
        state: GameState,
        companyId: CompanyId,
        cashOverride: Money? = null
    ): AiFactoryInvestmentDecision? {
        require(state.phase == GamePhase.PLANNING) {
            "AI factory investment decisions can only be made during planning."
        }
        require(companyId != state.playerCompanyId) {
            "The AI factory policy cannot invest for the player company."
        }
        val company = requireNotNull(state.companies[companyId]) {
            "AI company does not exist in this world."
        }
        require(company.status == CompanyStatus.ACTIVE) {
            "Only active AI companies can invest in production capacity."
        }

        val availableCash = cashOverride ?: company.cash
        require(availableCash.currency == state.baseCurrency && !availableCash.isNegative()) {
            "AI investment cash must be non-negative and use the world currency."
        }
        val capacity = state.productionCapacityFor(companyId, state.calendar)
        val projectedNeed = AiCompetitorManagementPolicy.projectedProductionNeed(state, companyId)
        val gap = (projectedNeed - capacity.totalCapacityUnits).coerceAtLeast(0L)
        if (gap < MINIMUM_GAP_UNITS) return null

        val facilities = state.factoryFacilities.values
            .filter { it.companyId == companyId }
            .sortedBy { it.id.value }
        val activeContract = state.contractManufacturingAgreements.values.any {
            it.companyId == companyId && it.isActiveFor(state.calendar)
        }
        val hasExpiredContract = state.contractManufacturingAgreements.values.any {
            it.companyId == companyId &&
                it.effectiveUntil.toQuarterOrdinal() < state.calendar.toQuarterOrdinal()
        }
        val hasConstructionInProgress = facilities.any {
            it.status == FactoryFacilityStatus.UNDER_CONSTRUCTION
        }
        val ownedFactoryCount = facilities.count { it.status != FactoryFacilityStatus.CLOSED }
        val cashReserve = requiredCashReserve(
            cash = availableCash,
            currentProductionFixedCosts = capacity.fixedOperatingCosts,
            currency = state.baseCurrency
        )

        if (gap <= LINE_CAPACITY_UNITS) {
            val facility = facilities.firstOrNull {
                it.status == FactoryFacilityStatus.OPERATIONAL
            }
            if (facility != null) {
                val lineId = ProductionLineId(
                    "ai-line-${company.id.value}-${state.calendar.year}-q${state.calendar.quarter}"
                )
                val investment = Money.fromMajorUnits(LINE_INVESTMENT_MAJOR_UNITS, state.baseCurrency)
                val addedAnnualReserve = Money.fromMajorUnits(
                    LINE_QUARTERLY_FIXED_COST_MAJOR_UNITS, state.baseCurrency
                ) * 4L
                if (lineId !in state.productionLines && canFund(
                        availableCash, investment, cashReserve, addedAnnualReserve
                    )
                ) {
                    return AiFactoryInvestmentDecision.ExpandLine(
                        companyId = companyId,
                        facilityId = facility.id,
                        line = ProductionLine(
                            id = lineId,
                            facilityId = facility.id,
                            name = "AI capacity expansion",
                            capacityUnitsPerQuarter = LINE_CAPACITY_UNITS,
                            unitCostMultiplierBasisPoints = 9_500L,
                            fixedOperatingCostPerQuarter = Money.fromMajorUnits(
                                LINE_QUARTERLY_FIXED_COST_MAJOR_UNITS, state.baseCurrency
                            )
                        ),
                        investment = investment
                    )
                }
            }
            return contractDecision(state, companyId, availableCash, cashReserve, activeContract)
        }

        val canBuildFactory = !hasConstructionInProgress &&
            ownedFactoryCount < MAX_OWNED_FACTORIES &&
            canFund(
                availableCash,
                Money.fromMajorUnits(FACTORY_INVESTMENT_MAJOR_UNITS, state.baseCurrency),
                cashReserve,
                Money.fromMajorUnits(FACTORY_QUARTERLY_FIXED_COST_MAJOR_UNITS, state.baseCurrency) * 4L
            )

        if ((gap > CONTRACT_CAPACITY_UNITS || hasExpiredContract) && canBuildFactory) {
            return buildFactory(state, companyId)
        }

        if (!activeContract && gap <= CONTRACT_CAPACITY_UNITS) {
            return contractDecision(state, companyId, availableCash, cashReserve, activeContract)
        }

        if (canBuildFactory) return buildFactory(state, companyId)

        return contractDecision(state, companyId, availableCash, cashReserve, activeContract)
    }

    private fun buildFactory(
        state: GameState,
        companyId: CompanyId
    ): AiFactoryInvestmentDecision.BuildFactory {
        val company = requireNotNull(state.companies[companyId])
        val facilityId = FactoryFacilityId(
            "ai-factory-${companyId.value}-${state.calendar.year}-q${state.calendar.quarter}"
        )
        return AiFactoryInvestmentDecision.BuildFactory(
            companyId = companyId,
            facility = FactoryFacility(
                id = facilityId,
                companyId = companyId,
                name = "${company.name} Expansion Plant",
                location = "Regional production network",
                status = FactoryFacilityStatus.UNDER_CONSTRUCTION,
                constructionQuartersRemaining = FACTORY_CONSTRUCTION_QUARTERS
            ),
            line = ProductionLine(
                id = ProductionLineId("${facilityId.value}-main-line"),
                facilityId = facilityId,
                name = "Main assembly line",
                capacityUnitsPerQuarter = FACTORY_CAPACITY_UNITS,
                unitCostMultiplierBasisPoints = 10_000L,
                fixedOperatingCostPerQuarter = Money.fromMajorUnits(
                    FACTORY_QUARTERLY_FIXED_COST_MAJOR_UNITS, state.baseCurrency
                )
            ),
            investment = Money.fromMajorUnits(FACTORY_INVESTMENT_MAJOR_UNITS, state.baseCurrency)
        )
    }

    private fun contractDecision(
        state: GameState,
        companyId: CompanyId,
        availableCash: Money,
        cashReserve: Money,
        activeContract: Boolean
    ): AiFactoryInvestmentDecision.SignContract? {
        if (activeContract) return null
        val contractId = ManufacturingContractId(
            "ai-contract-${companyId.value}-${state.calendar.year}-q${state.calendar.quarter}"
        )
        if (contractId in state.contractManufacturingAgreements) return null
        val signingFee = Money.fromMajorUnits(CONTRACT_SIGNING_FEE_MAJOR_UNITS, state.baseCurrency)
        val quarterlyFee = Money.fromMajorUnits(CONTRACT_QUARTERLY_FEE_MAJOR_UNITS, state.baseCurrency)
        val twoQuarterFeeReserve = quarterlyFee * 2L
        if (!canFund(availableCash, signingFee, cashReserve, twoQuarterFeeReserve)) {
            return null
        }
        return AiFactoryInvestmentDecision.SignContract(
            companyId = companyId,
            contract = ContractManufacturingAgreement(
                id = contractId,
                companyId = companyId,
                manufacturerName = "External Assembly Partner",
                capacityUnitsPerQuarter = CONTRACT_CAPACITY_UNITS,
                unitCostMultiplierBasisPoints = CONTRACT_UNIT_COST_BASIS_POINTS,
                quarterlyFee = quarterlyFee,
                effectiveFrom = state.calendar,
                effectiveUntil = state.calendar.nextQuarter()
            ),
            signingFee = signingFee
        )
    }

    internal fun requiredCashReserve(
        cash: Money,
        currentProductionFixedCosts: Money,
        currency: com.jaroapps.automotivetycoon.core.domain.model.CurrencyCode
    ): Money {
        val percentageReserve = cash.scaleByBasisPoints(MINIMUM_CASH_RESERVE_BASIS_POINTS)
        val annualOperatingReserve = (
            Money.fromMajorUnits(BASE_QUARTERLY_OVERHEAD_MAJOR_UNITS, currency) +
                currentProductionFixedCosts
            ) * 4L + Money.fromMajorUnits(ADDITIONAL_CASH_BUFFER_MAJOR_UNITS, currency)
        return Money(maxOf(percentageReserve.minorUnits, annualOperatingReserve.minorUnits), currency)
    }

    private fun canFund(
        cash: Money,
        upfrontInvestment: Money,
        cashReserve: Money,
        additionalOperatingReserve: Money
    ): Boolean =
        cash.minorUnits >= upfrontInvestment.minorUnits &&
            cash.minorUnits - upfrontInvestment.minorUnits >=
                cashReserve.minorUnits + additionalOperatingReserve.minorUnits

    private const val MINIMUM_GAP_UNITS = 250L
    private const val MINIMUM_CASH_RESERVE_BASIS_POINTS = 1_500L
    private const val BASE_QUARTERLY_OVERHEAD_MAJOR_UNITS = 5_800_000L
    private const val ADDITIONAL_CASH_BUFFER_MAJOR_UNITS = 5_000_000L
    private const val LINE_INVESTMENT_MAJOR_UNITS = 12_000_000L
    private const val LINE_QUARTERLY_FIXED_COST_MAJOR_UNITS = 250_000L
    private const val FACTORY_INVESTMENT_MAJOR_UNITS = 35_000_000L
    private const val FACTORY_QUARTERLY_FIXED_COST_MAJOR_UNITS = 600_000L
    private const val FACTORY_CONSTRUCTION_QUARTERS = 2
    private const val CONTRACT_SIGNING_FEE_MAJOR_UNITS = 1_500_000L
    private const val CONTRACT_QUARTERLY_FEE_MAJOR_UNITS = 200_000L
    private const val CONTRACT_UNIT_COST_BASIS_POINTS = 12_500L
}

sealed interface AiFactoryInvestmentDecision {
    val companyId: CompanyId
    val upfrontSpend: Money

    data class ExpandLine(
        override val companyId: CompanyId,
        val facilityId: FactoryFacilityId,
        val line: ProductionLine,
        val investment: Money
    ) : AiFactoryInvestmentDecision {
        override val upfrontSpend: Money get() = investment
    }

    data class BuildFactory(
        override val companyId: CompanyId,
        val facility: FactoryFacility,
        val line: ProductionLine,
        val investment: Money
    ) : AiFactoryInvestmentDecision {
        override val upfrontSpend: Money get() = investment
    }

    data class SignContract(
        override val companyId: CompanyId,
        val contract: ContractManufacturingAgreement,
        val signingFee: Money
    ) : AiFactoryInvestmentDecision {
        override val upfrontSpend: Money get() = signingFee
    }
}
