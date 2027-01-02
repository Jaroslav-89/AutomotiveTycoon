package com.jaroapps.automotivetycoon.feature.operations.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaroapps.automotivetycoon.core.domain.model.ContractManufacturingAgreement
import com.jaroapps.automotivetycoon.core.domain.model.FactoryFacility
import com.jaroapps.automotivetycoon.core.domain.model.FactoryFacilityId
import com.jaroapps.automotivetycoon.core.domain.model.FactoryFacilityStatus
import com.jaroapps.automotivetycoon.core.domain.model.ManufacturingContractId
import com.jaroapps.automotivetycoon.core.domain.model.Money
import com.jaroapps.automotivetycoon.core.domain.model.ProductionLine
import com.jaroapps.automotivetycoon.core.domain.model.ProductionLineId
import com.jaroapps.automotivetycoon.core.domain.model.GameState
import com.jaroapps.automotivetycoon.core.domain.model.GamePhase
import com.jaroapps.automotivetycoon.core.domain.model.ProductionLineStatus
import com.jaroapps.automotivetycoon.core.domain.model.productionCapacityFor
import com.jaroapps.automotivetycoon.feature.newgame.domain.repository.GameRepository
import com.jaroapps.automotivetycoon.feature.production.domain.usecase.AddProductionLineUseCase
import com.jaroapps.automotivetycoon.feature.production.domain.usecase.BuildFactoryUseCase
import com.jaroapps.automotivetycoon.feature.production.domain.usecase.SetFactoryFacilityOperatingStateUseCase
import com.jaroapps.automotivetycoon.feature.production.domain.usecase.SetProductionLineOperatingStateUseCase
import com.jaroapps.automotivetycoon.feature.production.domain.usecase.SellFactoryFacilityUseCase
import com.jaroapps.automotivetycoon.feature.production.domain.usecase.SellProductionLineUseCase
import com.jaroapps.automotivetycoon.feature.production.domain.usecase.SignManufacturingContractUseCase
import com.jaroapps.automotivetycoon.feature.production.domain.usecase.UpgradeProductionLineUseCase
import java.text.NumberFormat
import java.util.Currency
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ProductionLineUiItem(
    val id: String,
    val name: String,
    val status: String,
    val capacityUnits: Long,
    val unitCostMultiplierPercent: Int,
    val quarterlyFixedCostText: String,
    val isActive: Boolean
)

data class FactoryFacilityUiItem(
    val id: String,
    val name: String,
    val location: String,
    val status: String,
    val isOperational: Boolean,
    val constructionQuartersRemaining: Int,
    val ratedCapacityUnits: Long,
    val activeCapacityUnits: Long,
    val quarterlyFixedCostText: String,
    val lineCount: Int,
    val lines: List<ProductionLineUiItem>
)

data class ManufacturingContractUiItem(
    val manufacturerName: String,
    val capacityUnits: Long,
    val unitCostPremiumPercent: Int,
    val quarterlyFeeText: String,
    val periodLabel: String,
    val isActive: Boolean
)

data class ProductionAssetsUiState(
    val hasActiveGame: Boolean = false,
    val isPlanningPhase: Boolean = false,
    val isWorking: Boolean = false,
    val companyName: String? = null,
    val periodLabel: String? = null,
    val cashText: String = "—",
    val currencyCode: String = "",
    val currentFixedOperatingCostsText: String = "—",
    val ownedCapacityUnits: Long = 0L,
    val contractedCapacityUnits: Long = 0L,
    val totalCapacityUnits: Long = 0L,
    val facilities: List<FactoryFacilityUiItem> = emptyList(),
    val contracts: List<ManufacturingContractUiItem> = emptyList(),
    val errorMessage: String? = null
)

class ProductionAssetsViewModel(
    private val gameRepository: GameRepository,
    private val buildFactory: BuildFactoryUseCase,
    private val addProductionLine: AddProductionLineUseCase,
    private val signManufacturingContract: SignManufacturingContractUseCase
) : ViewModel() {
    private val setLineOperatingStateUseCase = SetProductionLineOperatingStateUseCase(gameRepository)
    private val setFacilityOperatingStateUseCase = SetFactoryFacilityOperatingStateUseCase(gameRepository)
    private val upgradeLineUseCase = UpgradeProductionLineUseCase(gameRepository)
    private val sellLineUseCase = SellProductionLineUseCase(gameRepository)
    private val sellFacilityUseCase = SellFactoryFacilityUseCase(gameRepository)

    private val _uiState = MutableStateFlow(ProductionAssetsUiState())
    val uiState = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            gameRepository.currentGame.collect { game ->
                val isWorking = _uiState.value.isWorking
                _uiState.value = game?.toUiState(isWorking)
                    ?: ProductionAssetsUiState(isWorking = isWorking)
            }
        }
        viewModelScope.launch {
            gameRepository.persistenceError.collect { error ->
                if (error != null) {
                    _uiState.update { it.copy(errorMessage = error) }
                }
            }
        }
    }

    fun constructFactory() = launchAction {
        val game = currentPlanningGame()
        val company = game.companies.getValue(game.playerCompanyId)
        val sequence = game.factoryFacilities.size + 1
        val facilityId = FactoryFacilityId(
            "${game.saveId}-factory-${game.calendar.year}-${game.calendar.quarter}-${sequence}"
        )
        val facility = FactoryFacility(
            id = facilityId,
            companyId = company.id,
            name = "Региональный сборочный завод",
            location = "Домашний рынок",
            status = FactoryFacilityStatus.UNDER_CONSTRUCTION,
            constructionQuartersRemaining = FACTORY_CONSTRUCTION_QUARTERS
        )
        val line = ProductionLine(
            id = ProductionLineId("${facilityId.value}-main-line"),
            facilityId = facilityId,
            name = "Основная сборочная линия",
            capacityUnitsPerQuarter = NEW_FACTORY_CAPACITY,
            unitCostMultiplierBasisPoints = 10_000L,
            fixedOperatingCostPerQuarter = Money.fromMajorUnits(
                NEW_FACTORY_QUARTERLY_FIXED_COST,
                game.baseCurrency
            )
        )
        buildFactory(
            facility = facility,
            productionLines = listOf(line),
            constructionInvestment = Money.fromMajorUnits(
                NEW_FACTORY_CONSTRUCTION_COST,
                game.baseCurrency
            )
        )
    }

    fun expandOperationalFactory() = launchAction {
        val game = currentPlanningGame()
        val company = game.companies.getValue(game.playerCompanyId)
        val facility = game.factoryFacilities.values
            .filter { it.companyId == company.id && it.status == FactoryFacilityStatus.OPERATIONAL }
            .sortedBy { it.id.value }
            .firstOrNull()
            ?: error("Нет действующего завода. Постройте новый завод и дождитесь завершения строительства.")

        val sequence = game.productionLines.size + 1
        val line = ProductionLine(
            id = ProductionLineId("${game.saveId}-line-${sequence}"),
            facilityId = facility.id,
            name = "Дополнительная сборочная линия",
            capacityUnitsPerQuarter = EXPANSION_LINE_CAPACITY,
            unitCostMultiplierBasisPoints = 9_500L,
            fixedOperatingCostPerQuarter = Money.fromMajorUnits(
                EXPANSION_LINE_QUARTERLY_FIXED_COST,
                game.baseCurrency
            )
        )
        addProductionLine(
            productionLine = line,
            investment = Money.fromMajorUnits(EXPANSION_LINE_INVESTMENT, game.baseCurrency)
        )
    }

    fun signShortTermManufacturingContract() = launchAction {
        val game = currentPlanningGame()
        val company = game.companies.getValue(game.playerCompanyId)
        val sequence = game.contractManufacturingAgreements.size + 1
        val contract = ContractManufacturingAgreement(
            id = ManufacturingContractId("${game.saveId}-contract-${sequence}"),
            companyId = company.id,
            manufacturerName = "Rapid Assembly Partners",
            capacityUnitsPerQuarter = CONTRACT_CAPACITY,
            unitCostMultiplierBasisPoints = CONTRACT_UNIT_COST_BASIS_POINTS,
            quarterlyFee = Money.fromMajorUnits(CONTRACT_QUARTERLY_FEE, game.baseCurrency),
            effectiveFrom = game.calendar,
            effectiveUntil = game.calendar.nextQuarter()
        )
        signManufacturingContract(
            contract = contract,
            signingFee = Money.fromMajorUnits(CONTRACT_SIGNING_FEE, game.baseCurrency)
        )
    }

    fun setLineOperatingState(
        lineId: String,
        active: Boolean,
        recommissioningCostMajorUnits: Long = 0L
    ) = launchAction {
        val game = currentPlanningGame()
        require(recommissioningCostMajorUnits >= 0L) { "Расходы на запуск не могут быть отрицательными." }
        setLineOperatingStateUseCase(
            lineId = ProductionLineId(lineId),
            active = active,
            recommissioningCost = Money.fromMajorUnits(
                recommissioningCostMajorUnits,
                game.baseCurrency
            )
        )
    }

    fun setFacilityOperatingState(
        facilityId: String,
        operational: Boolean,
        recommissioningCostMajorUnits: Long = 0L
    ) = launchAction {
        val game = currentPlanningGame()
        require(recommissioningCostMajorUnits >= 0L) { "Расходы на запуск не могут быть отрицательными." }
        setFacilityOperatingStateUseCase(
            facilityId = FactoryFacilityId(facilityId),
            operational = operational,
            recommissioningCost = Money.fromMajorUnits(
                recommissioningCostMajorUnits,
                game.baseCurrency
            )
        )
    }

    fun modernizeLine(
        lineId: String,
        addedCapacityUnits: Long,
        unitCostReductionBasisPoints: Long,
        investmentMajorUnits: Long,
        additionalFixedCostMajorUnits: Long
    ) = launchAction {
        val game = currentPlanningGame()
        require(investmentMajorUnits > 0L) { "Инвестиция должна быть положительной." }
        require(additionalFixedCostMajorUnits >= 0L) { "Постоянные расходы не могут быть отрицательными." }
        upgradeLineUseCase(
            lineId = ProductionLineId(lineId),
            addedCapacityUnits = addedCapacityUnits,
            unitCostReductionBasisPoints = unitCostReductionBasisPoints,
            investment = Money.fromMajorUnits(investmentMajorUnits, game.baseCurrency),
            additionalFixedOperatingCostPerQuarter = Money.fromMajorUnits(
                additionalFixedCostMajorUnits,
                game.baseCurrency
            )
        )
    }

    fun sellLine(lineId: String, saleProceedsMajorUnits: Long) = launchAction {
        val game = currentPlanningGame()
        require(saleProceedsMajorUnits >= 0L) { "Цена продажи не может быть отрицательной." }
        sellLineUseCase(
            lineId = ProductionLineId(lineId),
            saleProceeds = Money.fromMajorUnits(saleProceedsMajorUnits, game.baseCurrency)
        )
    }

    fun sellFacility(facilityId: String, saleProceedsMajorUnits: Long) = launchAction {
        val game = currentPlanningGame()
        require(saleProceedsMajorUnits >= 0L) { "Цена продажи не может быть отрицательной." }
        sellFacilityUseCase(
            facilityId = FactoryFacilityId(facilityId),
            saleProceeds = Money.fromMajorUnits(saleProceedsMajorUnits, game.baseCurrency)
        )
    }

    private fun currentPlanningGame(): GameState {
        val game = requireNotNull(gameRepository.currentGame.value) {
            "Сначала создайте или загрузите компанию."
        }
        require(game.phase == GamePhase.PLANNING) {
            "Производственные активы можно изменять только на этапе планирования."
        }
        return game
    }

    private fun launchAction(action: suspend () -> Unit) {
        if (_uiState.value.isWorking) return
        viewModelScope.launch {
            _uiState.update { it.copy(isWorking = true, errorMessage = null) }
            try {
                action()
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.update {
                    it.copy(
                        errorMessage = exception.message
                            ?: "Не удалось изменить производственные мощности."
                    )
                }
            } finally {
                _uiState.update { it.copy(isWorking = false) }
            }
        }
    }

    private fun GameState.toUiState(isWorking: Boolean): ProductionAssetsUiState {
        val company = companies.getValue(playerCompanyId)
        val capacity = productionCapacityFor(company.id, calendar)
        val companyFacilities = factoryFacilities.values
            .filter { it.companyId == company.id }
            .sortedBy { it.id.value }
        val facilityItems = companyFacilities.map { facility ->
            val lines = productionLines.values
                .filter { it.facilityId == facility.id }
                .sortedBy { it.id.value }
            val ratedCapacity = lines.sumOf { it.capacityUnitsPerQuarter }
            val activeLines = if (facility.status == FactoryFacilityStatus.OPERATIONAL) {
                lines.filter { it.status == ProductionLineStatus.ACTIVE }
            } else {
                emptyList()
            }
            val activeCapacity = activeLines.sumOf { it.capacityUnitsPerQuarter }
            val lineItems = lines.map { line ->
                val isActive = facility.status == FactoryFacilityStatus.OPERATIONAL &&
                    line.status == ProductionLineStatus.ACTIVE
                ProductionLineUiItem(
                    id = line.id.value,
                    name = line.name,
                    status = when {
                        facility.status == FactoryFacilityStatus.CLOSED -> "Площадка законсервирована"
                        isActive -> "Работает"
                        else -> "Остановлена"
                    },
                    capacityUnits = line.capacityUnitsPerQuarter,
                    unitCostMultiplierPercent = (line.unitCostMultiplierBasisPoints / 100L).toInt(),
                    quarterlyFixedCostText = (
                        if (isActive) line.fixedOperatingCostPerQuarter else Money.zero(baseCurrency)
                    ).formatForDashboard(),
                    isActive = isActive
                )
            }
            FactoryFacilityUiItem(
                id = facility.id.value,
                name = facility.name,
                location = facility.location,
                status = when (facility.status) {
                    FactoryFacilityStatus.UNDER_CONSTRUCTION -> "Строится"
                    FactoryFacilityStatus.OPERATIONAL -> "Работает"
                    FactoryFacilityStatus.CLOSED -> "Законсервирован"
                },
                isOperational = facility.status == FactoryFacilityStatus.OPERATIONAL,
                constructionQuartersRemaining = facility.constructionQuartersRemaining,
                ratedCapacityUnits = ratedCapacity,
                activeCapacityUnits = activeCapacity,
                quarterlyFixedCostText = activeLines.fold(Money.zero(baseCurrency)) { total, line ->
                    total + line.fixedOperatingCostPerQuarter
                }.formatForDashboard(),
                lineCount = lines.size,
                lines = lineItems
            )
        }
        val contractItems = contractManufacturingAgreements.values
            .filter { it.companyId == company.id }
            .sortedBy { it.id.value }
            .map { contract ->
                ManufacturingContractUiItem(
                    manufacturerName = contract.manufacturerName,
                    capacityUnits = contract.capacityUnitsPerQuarter,
                    unitCostPremiumPercent = (
                        (contract.unitCostMultiplierBasisPoints - 10_000L) / 100L
                    ).toInt(),
                    quarterlyFeeText = contract.quarterlyFee.formatForDashboard(),
                    periodLabel = "${contract.effectiveFrom.year} Q${contract.effectiveFrom.quarter} — " +
                        "${contract.effectiveUntil.year} Q${contract.effectiveUntil.quarter}",
                    isActive = contract.isActiveFor(calendar)
                )
            }

        return ProductionAssetsUiState(
            hasActiveGame = true,
            isPlanningPhase = phase == GamePhase.PLANNING,
            isWorking = isWorking,
            companyName = company.name,
            periodLabel = "${calendar.year} · Q${calendar.quarter}",
            cashText = company.cash.formatForDashboard(),
            currencyCode = baseCurrency.name,
            currentFixedOperatingCostsText = capacity.fixedOperatingCosts.formatForDashboard(),
            ownedCapacityUnits = capacity.ownedCapacityUnits,
            contractedCapacityUnits = capacity.contractedCapacityUnits,
            totalCapacityUnits = capacity.totalCapacityUnits,
            facilities = facilityItems,
            contracts = contractItems
        )
    }

    private fun Money.formatForDashboard(): String {
        val formatter = NumberFormat.getCurrencyInstance()
        formatter.currency = Currency.getInstance(currency.name)
        return formatter.format(minorUnits.toDouble() / currency.minorUnitsPerMajorUnit)
    }

    private companion object {
        const val NEW_FACTORY_CAPACITY = 2_500L
        const val FACTORY_CONSTRUCTION_QUARTERS = 2
        const val NEW_FACTORY_CONSTRUCTION_COST = 35_000_000L
        const val NEW_FACTORY_QUARTERLY_FIXED_COST = 600_000L

        const val EXPANSION_LINE_CAPACITY = 1_200L
        const val EXPANSION_LINE_INVESTMENT = 12_000_000L
        const val EXPANSION_LINE_QUARTERLY_FIXED_COST = 250_000L

        const val CONTRACT_CAPACITY = 3_000L
        const val CONTRACT_UNIT_COST_BASIS_POINTS = 12_500L
        const val CONTRACT_SIGNING_FEE = 1_500_000L
        const val CONTRACT_QUARTERLY_FEE = 200_000L
    }
}
