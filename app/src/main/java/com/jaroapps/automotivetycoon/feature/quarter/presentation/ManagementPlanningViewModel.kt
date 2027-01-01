package com.jaroapps.automotivetycoon.feature.quarter.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaroapps.automotivetycoon.core.domain.model.BrandId
import com.jaroapps.automotivetycoon.core.domain.model.CurrencyCode
import com.jaroapps.automotivetycoon.core.domain.model.GameState
import com.jaroapps.automotivetycoon.core.domain.model.MarketSegment
import com.jaroapps.automotivetycoon.feature.newgame.domain.repository.GameRepository
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.AnnualManagementPlan
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.ManagementPlanExecutor
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.ManagementPlanningSession
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.QuarterOrders
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.ManagementPlanValidationResult
import com.jaroapps.automotivetycoon.feature.quarter.domain.usecase.InitializeManagementPlanningSessionUseCase
import com.jaroapps.automotivetycoon.feature.quarter.domain.usecase.ReviewManagementProposalUseCase
import com.jaroapps.automotivetycoon.feature.quarter.domain.repository.ManagementPlanningRepository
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

data class ManagementPlanningUiState(
    val hasActiveGame: Boolean = false,
    val companyName: String? = null,
    val periodLabel: String? = null,
    val directorLabel: String = "—",
    val cashLabel: String = "—",
    val currency: CurrencyCode? = null,
    val brandOptions: List<ManagementBrandOption> = emptyList(),
    val defaultStrategicFocus: MarketSegment = MarketSegment.ECONOMY,
    val session: ManagementPlanningSession? = null,
    val validation: ManagementPlanValidationResult? = null,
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
    private val initializeSession: InitializeManagementPlanningSessionUseCase,
    private val reviewProposal: ReviewManagementProposalUseCase
) : ViewModel() {
    private val _uiState = MutableStateFlow(ManagementPlanningUiState())
    val uiState = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            gameRepository.currentGame.collect {
                initializeSession()
            }
        }
        viewModelScope.launch {
            combine(
                gameRepository.currentGame,
                planningRepository.currentSession
            ) { game, session ->
                createUiState(game, session)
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

    private fun performAction(action: suspend () -> Any?) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            try {
                action()
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.update {
                    it.copy(errorMessage = exception.message ?: "Не удалось сохранить решение.")
                }
            } finally {
                _uiState.update { it.copy(isBusy = false) }
            }
        }
    }

    private fun createUiState(
        game: GameState?,
        session: ManagementPlanningSession?
    ): ManagementPlanningUiState {
        if (game == null) return ManagementPlanningUiState()
        val company = game.companies[game.playerCompanyId]
            ?: return ManagementPlanningUiState()
        val director = company.directorId?.let(game.directors::get)
        val activeSession = session?.takeIf {
            it.gameSaveId == game.saveId && it.period == game.calendar
        }
        val validation = activeSession?.let { currentSession ->
            currentSession.approvedPlanOrNull()?.let { approvedPlan ->
                ManagementPlanExecutor.prepareExecution(
                    state = game,
                    approvedPlan = approvedPlan,
                    yearToDateSpending = currentSession.yearToDateSpending
                ).validation
            }
        }

        return ManagementPlanningUiState(
            hasActiveGame = true,
            companyName = company.name,
            periodLabel = "${game.calendar.year} · Q${game.calendar.quarter}",
            directorLabel = director?.name ?: "Ручное управление",
            cashLabel = game.formatCash(company.cash.minorUnits, game.baseCurrency),
            currency = game.baseCurrency,
            brandOptions = company.brandIds
                .mapNotNull(game.brands::get)
                .sortedBy { it.name }
                .map { ManagementBrandOption(it.id, it.name) },
            defaultStrategicFocus = company.productIds
                .mapNotNull(game.products::get)
                .firstOrNull()
                ?.targetSegment ?: MarketSegment.ECONOMY,
            session = activeSession,
            validation = validation
        )
    }

    private fun GameState.formatCash(minorUnits: Long, currency: CurrencyCode): String {
        val majorUnits = minorUnits / currency.minorUnitsPerMajorUnit
        return "%,d %s".format(majorUnits, currency.name)
    }
}
