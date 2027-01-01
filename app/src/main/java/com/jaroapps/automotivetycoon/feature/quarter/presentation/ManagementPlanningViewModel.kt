package com.jaroapps.automotivetycoon.feature.quarter.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaroapps.automotivetycoon.core.domain.model.BrandId
import com.jaroapps.automotivetycoon.core.domain.model.CurrencyCode
import com.jaroapps.automotivetycoon.core.domain.model.GamePhase
import com.jaroapps.automotivetycoon.core.domain.model.GameState
import com.jaroapps.automotivetycoon.core.domain.model.MarketSegment
import com.jaroapps.automotivetycoon.core.domain.model.ProductId
import com.jaroapps.automotivetycoon.core.domain.model.ProductStatus
import com.jaroapps.automotivetycoon.core.domain.model.Money
import com.jaroapps.automotivetycoon.core.domain.model.productionCapacityFor
import com.jaroapps.automotivetycoon.feature.newgame.domain.repository.GameRepository
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.AnnualManagementPlan
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.ManagementPlanExecutor
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.ManagementPlanningSession
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.QuarterOrders
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.QuarterReport
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.ManagementPlanValidationResult
import com.jaroapps.automotivetycoon.feature.quarter.domain.usecase.AdvanceQuarterUseCase
import com.jaroapps.automotivetycoon.feature.quarter.domain.usecase.ContinueToNextQuarterUseCase
import com.jaroapps.automotivetycoon.feature.quarter.domain.usecase.InitializeManagementPlanningSessionUseCase
import com.jaroapps.automotivetycoon.feature.quarter.domain.usecase.ReviewManagementProposalUseCase
import com.jaroapps.automotivetycoon.feature.quarter.domain.repository.ManagementPlanningRepository
import com.jaroapps.automotivetycoon.feature.quarter.domain.repository.QuarterReportRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ManagementBrandOption(
    val id: BrandId,
    val name: String
)

data class ManagementProductOption(
    val id: ProductId,
    val name: String,
    val segment: MarketSegment,
    val listPrice: Money,
    val inventoryUnits: Long,
    val defaultTargetUnits: Long
)

data class ManagementPlanningUiState(
    val hasActiveGame: Boolean = false,
    val companyName: String? = null,
    val periodLabel: String? = null,
    val directorLabel: String = "—",
    val cashLabel: String = "—",
    val currency: CurrencyCode? = null,
    val gamePhase: GamePhase? = null,
    val playerCompanyActive: Boolean = false,
    val productionCapacityUnits: Long = 0L,
    val brandOptions: List<ManagementBrandOption> = emptyList(),
    val productOptions: List<ManagementProductOption> = emptyList(),
    val defaultStrategicFocus: MarketSegment = MarketSegment.ECONOMY,
    val session: ManagementPlanningSession? = null,
    val validation: ManagementPlanValidationResult? = null,
    val latestReport: QuarterReport? = null,
    val isBusy: Boolean = false,
    val errorMessage: String? = null
) {
    val hasApprovedAnnualPlan: Boolean
        get() = session?.annual?.approvedDecisions != null

    val hasApprovedQuarterlyOrders: Boolean
        get() = session?.quarterly?.approvedDecisions != null

    val hasPendingAnnualProposal: Boolean
        get() = session?.annual?.isPending == true

    val hasPendingQuarterlyProposal: Boolean
        get() = session?.quarterly?.isPending == true

    val isPlanReady: Boolean
        get() = validation?.isValid == true
}

class ManagementPlanningViewModel(
    private val gameRepository: GameRepository,
    planningRepository: ManagementPlanningRepository,
    reportRepository: QuarterReportRepository,
    private val initializeSession: InitializeManagementPlanningSessionUseCase,
    private val reviewProposal: ReviewManagementProposalUseCase,
    private val advanceQuarter: AdvanceQuarterUseCase,
    private val continueToNextQuarterUseCase: ContinueToNextQuarterUseCase
) : ViewModel() {
    private val _uiState = MutableStateFlow(ManagementPlanningUiState())
    val uiState = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            gameRepository.currentGame.collect { game ->
                if (game?.phase == GamePhase.PLANNING) {
                    initializeSession()
                }
            }
        }
        viewModelScope.launch {
            combine(
                gameRepository.currentGame,
                planningRepository.currentSession,
                reportRepository.reports
            ) { game, session, reports ->
                createUiState(game, session, reports)
            }.collect { state ->
                _uiState.value = state
            }
        }
    }

    fun acceptAnnual() = performAction { reviewProposal.acceptAnnual() }
    fun declineAnnual() = performAction { reviewProposal.declineAnnual() }
    fun saveManualAnnual(plan: AnnualManagementPlan) =
        performAction { reviewProposal.saveManualAnnual(plan) }
    fun editAnnual(plan: AnnualManagementPlan) =
        performAction { reviewProposal.editAnnual(plan) }

    fun acceptQuarterly() = performAction { reviewProposal.acceptQuarterly() }
    fun declineQuarterly() = performAction { reviewProposal.declineQuarterly() }
    fun saveManualQuarterly(orders: QuarterOrders) =
        performAction { reviewProposal.saveManualQuarterly(orders) }
    fun editQuarterly(orders: QuarterOrders) =
        performAction { reviewProposal.editQuarterly(orders) }

    fun resolveCurrentQuarter() = performAction { advanceQuarter() }
    fun continueToNextQuarter() = performAction { continueToNextQuarterUseCase() }

    private fun performAction(action: suspend () -> Any?) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            try {
                action()
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.update {
                    it.copy(errorMessage = exception.message ?: "Не удалось выполнить действие.")
                }
            } finally {
                _uiState.update { it.copy(isBusy = false) }
            }
        }
    }

    private fun createUiState(
        game: GameState?,
        session: ManagementPlanningSession?,
        reports: List<QuarterReport>
    ): ManagementPlanningUiState {
        if (game == null) return ManagementPlanningUiState()
        val company = game.companies[game.playerCompanyId]
            ?: return ManagementPlanningUiState()
        val director = company.directorId?.let(game.directors::get)
        val activeSession = session?.takeIf {
            it.gameSaveId == game.saveId && it.period == game.calendar
        }
        val validation = if (game.phase == GamePhase.PLANNING) {
            activeSession?.let { currentSession ->
                currentSession.approvedPlanOrNull()?.let { approvedPlan ->
                    ManagementPlanExecutor.prepareExecution(
                        state = game,
                        approvedPlan = approvedPlan,
                        yearToDateSpending = currentSession.yearToDateSpending
                    ).validation
                }
            }
        } else {
            null
        }
        val activeProducts = company.productIds
            .mapNotNull(game.products::get)
            .filter { it.status == ProductStatus.ACTIVE }
            .sortedBy { it.id.value }
        val availableCapacity = game.productionCapacityFor(company.id, game.calendar).totalCapacityUnits
        val defaultTotal = availableCapacity - availableCapacity / 4L
        val baseTarget = if (activeProducts.isEmpty()) 0L else defaultTotal / activeProducts.size
        var assignedRemainder = if (activeProducts.isEmpty()) 0L else defaultTotal % activeProducts.size
        val productOptions = activeProducts.map { product ->
            val target = baseTarget + if (assignedRemainder > 0L) 1L else 0L
            if (assignedRemainder > 0L) assignedRemainder--
            ManagementProductOption(
                id = product.id,
                name = product.name,
                segment = product.targetSegment,
                listPrice = product.listPrice,
                inventoryUnits = product.inventoryUnits,
                defaultTargetUnits = target
            )
        }
        val latestReport = reports.lastOrNull {
            it.saveId == game.saveId && it.period == game.calendar
        }

        return ManagementPlanningUiState(
            hasActiveGame = true,
            companyName = company.name,
            periodLabel = "${game.calendar.year} · Q${game.calendar.quarter}",
            directorLabel = director?.name ?: "Ручное управление",
            cashLabel = game.formatCash(company.cash.minorUnits, game.baseCurrency),
            currency = game.baseCurrency,
            gamePhase = game.phase,
            playerCompanyActive = company.status == com.jaroapps.automotivetycoon.core.domain.model.CompanyStatus.ACTIVE,
            productionCapacityUnits = availableCapacity,
            brandOptions = company.brandIds
                .mapNotNull(game.brands::get)
                .sortedBy { it.name }
                .map { ManagementBrandOption(it.id, it.name) },
            productOptions = productOptions,
            defaultStrategicFocus = activeProducts.firstOrNull()?.targetSegment ?: MarketSegment.ECONOMY,
            session = activeSession,
            validation = validation,
            latestReport = latestReport
        )
    }

    private fun GameState.formatCash(minorUnits: Long, currency: CurrencyCode): String {
        val majorUnits = minorUnits / currency.minorUnitsPerMajorUnit
        return "%,d %s".format(majorUnits, currency.name)
    }
}
