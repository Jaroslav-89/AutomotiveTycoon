package com.jaroapps.automotivetycoon.feature.products.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaroapps.automotivetycoon.core.domain.model.BrandId
import com.jaroapps.automotivetycoon.core.domain.model.CurrencyCode
import com.jaroapps.automotivetycoon.core.domain.model.CompanyStatus
import com.jaroapps.automotivetycoon.core.domain.model.GamePhase
import com.jaroapps.automotivetycoon.core.domain.model.GameState
import com.jaroapps.automotivetycoon.core.domain.model.MarketSegment
import com.jaroapps.automotivetycoon.core.domain.model.Money
import com.jaroapps.automotivetycoon.core.domain.model.VehicleDevelopmentStatus
import com.jaroapps.automotivetycoon.core.domain.model.ProductStatus
import com.jaroapps.automotivetycoon.core.domain.model.VehicleDevelopmentDuration
import com.jaroapps.automotivetycoon.core.domain.model.VehicleDevelopmentProjectId
import com.jaroapps.automotivetycoon.core.domain.model.VehicleDevelopmentRisk
import com.jaroapps.automotivetycoon.feature.engineering.domain.model.EngineeringPhaseStatus
import com.jaroapps.automotivetycoon.feature.engineering.domain.model.EngineeringProgrammePlanner
import com.jaroapps.automotivetycoon.feature.products.domain.model.VehicleProductLifecyclePolicy
import com.jaroapps.automotivetycoon.core.domain.model.productionCapacityFor
import com.jaroapps.automotivetycoon.feature.newgame.domain.repository.GameRepository
import com.jaroapps.automotivetycoon.feature.products.domain.model.VehicleDevelopmentProjectFactory
import com.jaroapps.automotivetycoon.feature.products.domain.usecase.LaunchVehicleDevelopmentProjectUseCase
import com.jaroapps.automotivetycoon.feature.products.domain.usecase.StartVehicleDevelopmentProjectUseCase
import com.jaroapps.automotivetycoon.feature.quarter.domain.repository.ManagementPlanningRepository
import java.text.NumberFormat
import java.util.Currency
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

data class ProductBrandUiItem(
    val id: BrandId,
    val name: String
)

data class VehiclePortfolioUiItem(
    val name: String,
    val brandName: String,
    val segment: String,
    val listPriceText: String,
    val unitCostText: String,
    val qualityPercent: Int,
    val inventoryUnits: Long,
    val ageQuarters: Int,
    val status: String,
    val lifecycleBand: String,
    val generationNumber: Int,
    val refreshCount: Int
)

data class VehicleDevelopmentUiItem(
    val id: VehicleDevelopmentProjectId,
    val modelName: String,
    val brandName: String,
    val segment: String,
    val durationLabel: String,
    val riskLabel: String,
    val totalBudgetText: String,
    val paidBudgetText: String,
    val nextInstallmentText: String?,
    val progressLabel: String,
    val progressFraction: Float,
    val qualityLabel: String?,
    val statusLabel: String,
    val canLaunch: Boolean,
    val currentStageLabel: String,
    val stageTimelineLabel: String,
    val stageBudgetEstimateText: String?,
    val completedEngineeringStages: Int,
    val totalEngineeringStages: Int
)

data class ProductsUiState(
    val hasActiveGame: Boolean = false,
    val isPlanningPhase: Boolean = false,
    val isCompanyActive: Boolean = false,
    val isBusy: Boolean = false,
    val companyName: String? = null,
    val periodLabel: String? = null,
    val cashText: String = "—",
    val currency: CurrencyCode? = null,
    val annualRAndDBudgetText: String = "—",
    val rAndDSpentYtdText: String = "—",
    val rAndDAvailableText: String = "—",
    val hasApprovedAnnualPlan: Boolean = false,
    val hasApprovedQuarterlyOrders: Boolean = false,
    val availableProductionCapacity: Long = 0L,
    val brands: List<ProductBrandUiItem> = emptyList(),
    val products: List<VehiclePortfolioUiItem> = emptyList(),
    val projects: List<VehicleDevelopmentUiItem> = emptyList(),
    val errorMessage: String? = null
) {
    val canStartProject: Boolean
        get() = hasActiveGame && isPlanningPhase && isCompanyActive &&
            hasApprovedAnnualPlan && !isBusy && brands.isNotEmpty()

    val canLaunchProject: Boolean
        get() = hasActiveGame && isPlanningPhase && isCompanyActive &&
            !hasApprovedQuarterlyOrders && !isBusy
}

class ProductsViewModel(
    private val gameRepository: GameRepository,
    planningRepository: ManagementPlanningRepository,
    private val startProject: StartVehicleDevelopmentProjectUseCase,
    private val launchProject: LaunchVehicleDevelopmentProjectUseCase
) : ViewModel() {
    private val _uiState = MutableStateFlow(ProductsUiState())
    val uiState = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                gameRepository.currentGame,
                planningRepository.currentSession
            ) { game, session ->
                createUiState(game, session)
            }.collect { state ->
                val busy = _uiState.value.isBusy
                _uiState.value = state.copy(isBusy = busy)
            }
        }
        viewModelScope.launch {
            gameRepository.persistenceError.collect { error ->
                if (error != null) _uiState.update { it.copy(errorMessage = error) }
            }
        }
    }

    fun startNewProject(
        modelName: String,
        brandId: BrandId,
        segment: MarketSegment,
        duration: VehicleDevelopmentDuration,
        risk: VehicleDevelopmentRisk,
        pricePositionBasisPoints: Long,
        targetQualityIndex: Double
    ) = performAction {
        val state = requireNotNull(gameRepository.currentGame.value) {
            "Сначала создайте или загрузите компанию."
        }
        require(state.phase == GamePhase.PLANNING) {
            "Проект можно начать только на этапе планирования."
        }
        val company = state.companies.getValue(state.playerCompanyId)
        val sequence = state.vehicleDevelopmentProjects.size + 1
        val projectId = VehicleDevelopmentProjectId(
            "${state.saveId}-development-${state.calendar.year}-${state.calendar.quarter}-${sequence}"
        )
        val project = VehicleDevelopmentProjectFactory.create(
            id = projectId,
            companyId = company.id,
            brandId = brandId,
            modelName = modelName,
            targetSegment = segment,
            duration = duration,
            risk = risk,
            pricePositionBasisPoints = pricePositionBasisPoints,
            targetQualityIndex = targetQualityIndex,
            currency = state.baseCurrency
        )
        startProject(project)
    }

    fun launchCompletedProject(projectId: VehicleDevelopmentProjectId) = performAction {
        launchProject(projectId)
    }

    private fun performAction(action: suspend () -> Unit) {
        if (_uiState.value.isBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            try {
                action()
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.update {
                    it.copy(
                        errorMessage = exception.message
                            ?: "Не удалось выполнить операцию с моделью."
                    )
                }
            } finally {
                _uiState.update { it.copy(isBusy = false) }
            }
        }
    }

    private fun createUiState(
        game: GameState?,
        session: com.jaroapps.automotivetycoon.feature.quarter.domain.model.ManagementPlanningSession?
    ): ProductsUiState {
        if (game == null) return ProductsUiState()
        val company = game.companies[game.playerCompanyId]
            ?: return ProductsUiState()
        val currentSession = session?.takeIf {
            it.gameSaveId == game.saveId && it.period == game.calendar
        }
        val annualPlan = currentSession?.annual?.approvedDecisions
        val rAndDLimit = annualPlan?.annualSpendingLimits?.researchAndDevelopment
            ?: Money.zero(game.baseCurrency)
        val ytdRAndD = currentSession?.yearToDateSpending?.researchAndDevelopment
            ?: Money.zero(game.baseCurrency)
        val committedNextInstallments = game.vehicleDevelopmentProjects.values
            .filter {
                it.companyId == company.id &&
                    (it.status == VehicleDevelopmentStatus.IN_PROGRESS ||
                        it.status == VehicleDevelopmentStatus.PAUSED)
            }
            .fold(Money.zero(game.baseCurrency)) { total, project ->
                total + project.nextInstallment()
            }
        val remainingRAndD = Money(
            (rAndDLimit.minorUnits - ytdRAndD.minorUnits -
                committedNextInstallments.minorUnits).coerceAtLeast(0L),
            game.baseCurrency
        )
        val brandsById = company.brandIds
            .mapNotNull(game.brands::get)
            .associateBy { it.id }
        val portfolio = company.productIds
            .mapNotNull(game.products::get)
            .sortedWith(compareBy({ it.status != ProductStatus.ACTIVE }, { it.name }))
            .map { product ->
                val lifecycle = VehicleProductLifecyclePolicy.assess(product)
                VehiclePortfolioUiItem(
                    name = product.name,
                    brandName = brandsById[product.brandId]?.name ?: "—",
                    segment = product.targetSegment.name,
                    listPriceText = product.listPrice.formatForDashboard(),
                    unitCostText = product.unitProductionCost.formatForDashboard(),
                    qualityPercent = (product.qualityIndex * 100.0).roundToInt(),
                    inventoryUnits = product.inventoryUnits,
                    ageQuarters = product.modelAgeQuarters,
                    status = if (product.status == ProductStatus.ACTIVE) "В продаже" else "Снят с производства",
                    lifecycleBand = lifecycle.band.title,
                    generationNumber = lifecycle.generationNumber,
                    refreshCount = lifecycle.refreshCount
                )
            }
        val projects = game.vehicleDevelopmentProjects.values
            .filter { it.companyId == company.id }
            .sortedBy { it.id.value }
            .map { project ->
                val remainingInstallment = if (
                    project.status == VehicleDevelopmentStatus.IN_PROGRESS ||
                    project.status == VehicleDevelopmentStatus.PAUSED
                ) project.nextInstallment().formatForDashboard() else null
                val programme = EngineeringProgrammePlanner.plan(project)
                val currentPhaseProgress = programme.currentPhaseProgress
                val timeline = programme.phases.joinToString(" · ") { phase ->
                    val marker = when (phase.status) {
                        EngineeringPhaseStatus.COMPLETED -> "✓"
                        EngineeringPhaseStatus.IN_PROGRESS -> "●"
                        EngineeringPhaseStatus.PAUSED -> "Ⅱ"
                        EngineeringPhaseStatus.WAITING_FOR_PLAYER -> "▶"
                        EngineeringPhaseStatus.UPCOMING -> "○"
                    }
                    marker + " " + phase.phase.title
                }
                VehicleDevelopmentUiItem(
                    id = project.id,
                    modelName = project.modelName,
                    brandName = brandsById[project.brandId]?.name ?: "—",
                    segment = project.targetSegment.name,
                    durationLabel = project.duration.displayName,
                    riskLabel = project.risk.displayName,
                    totalBudgetText = project.totalBudget.formatForDashboard(),
                    paidBudgetText = project.amountPaid.formatForDashboard(),
                    nextInstallmentText = remainingInstallment,
                    progressLabel = "${project.quartersCompleted}/${project.duration.quarters} кварталов",
                    progressFraction = project.quartersCompleted.toFloat() / project.duration.quarters,
                    qualityLabel = project.resolvedQualityIndex?.let {
                        "${(it * 100.0).roundToInt()}%"
                    },
                    statusLabel = when (project.status) {
                        VehicleDevelopmentStatus.IN_PROGRESS -> "В разработке"
                        VehicleDevelopmentStatus.PAUSED -> "Приостановлен"
                        VehicleDevelopmentStatus.COMPLETED -> "Готов к запуску"
                        VehicleDevelopmentStatus.LAUNCHED -> "Запущен"
                    },
                    canLaunch = project.status == VehicleDevelopmentStatus.COMPLETED,
                    currentStageLabel = currentPhaseProgress?.phase?.title ?: "Инженерная программа завершена",
                    stageTimelineLabel = timeline,
                    stageBudgetEstimateText = currentPhaseProgress
                        ?.takeIf { it.phase != com.jaroapps.automotivetycoon.feature.engineering.domain.model.EngineeringProgrammePhase.MANUAL_LAUNCH }
                        ?.budgetEstimate
                        ?.formatForDashboard(),
                    completedEngineeringStages = programme.completedEngineeringPhases,
                    totalEngineeringStages = programme.engineeringPhaseCount
                )
            }
        return ProductsUiState(
            hasActiveGame = true,
            isPlanningPhase = game.phase == GamePhase.PLANNING,
            isCompanyActive = company.status == CompanyStatus.ACTIVE,
            companyName = company.name,
            periodLabel = "${game.calendar.year} · Q${game.calendar.quarter}",
            cashText = company.cash.formatForDashboard(),
            currency = game.baseCurrency,
            annualRAndDBudgetText = rAndDLimit.formatForDashboard(),
            rAndDSpentYtdText = ytdRAndD.formatForDashboard(),
            rAndDAvailableText = remainingRAndD.formatForDashboard(),
            hasApprovedAnnualPlan = annualPlan != null,
            hasApprovedQuarterlyOrders = currentSession?.quarterly?.approvedDecisions != null,
            availableProductionCapacity = game.productionCapacityFor(company.id, game.calendar).totalCapacityUnits,
            brands = brandsById.values.sortedBy { it.name }.map { ProductBrandUiItem(it.id, it.name) },
            products = portfolio,
            projects = projects
        )
    }

    private fun Money.formatForDashboard(): String {
        val formatter = NumberFormat.getCurrencyInstance()
        formatter.currency = Currency.getInstance(currency.name)
        return formatter.format(minorUnits.toDouble() / currency.minorUnitsPerMajorUnit)
    }

}
