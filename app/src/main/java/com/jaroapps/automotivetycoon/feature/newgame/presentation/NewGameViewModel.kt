package com.jaroapps.automotivetycoon.feature.newgame.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaroapps.automotivetycoon.core.domain.model.DirectorArchetype
import com.jaroapps.automotivetycoon.core.domain.model.MarketSegment
import com.jaroapps.automotivetycoon.core.domain.model.StrategicProfile
import com.jaroapps.automotivetycoon.feature.newgame.domain.model.PlayerStartScenario
import com.jaroapps.automotivetycoon.feature.newgame.domain.model.NewGameConfig
import com.jaroapps.automotivetycoon.feature.newgame.domain.repository.GameRepository
import com.jaroapps.automotivetycoon.feature.newgame.domain.repository.GameSaveSummary
import com.jaroapps.automotivetycoon.feature.newgame.domain.usecase.CreateNewGameUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlin.random.Random

data class NewGameUiState(
    val companyName: String = "Northstar Automotive",
    val brandName: String = "Northstar",
    val strategicProfile: StrategicProfile = StrategicProfile.MASS_MARKET,
    val targetSegment: MarketSegment = MarketSegment.ECONOMY,
    val startScenario: PlayerStartScenario = PlayerStartScenario.REGIONAL_MANUFACTURER,
    val initialCapitalMillions: String = "250",
    val directorArchetype: DirectorArchetype? = null,
    val savedGames: List<GameSaveSummary> = emptyList(),
    val isCreating: Boolean = false,
    val loadingSaveId: String? = null,
    val deletingSaveId: String? = null,
    val errorMessage: String? = null
)

sealed interface NewGameEvent {
    data object Created : NewGameEvent
    data object Loaded : NewGameEvent
}

class NewGameViewModel(
    private val createNewGame: CreateNewGameUseCase,
    private val gameRepository: GameRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(NewGameUiState())
    val uiState = _uiState.asStateFlow()

    private val eventsChannel = Channel<NewGameEvent>(Channel.BUFFERED)
    val events = eventsChannel.receiveAsFlow()

    init {
        viewModelScope.launch {
            gameRepository.savedGames.collect { saves ->
                _uiState.update { it.copy(savedGames = saves) }
            }
        }
        viewModelScope.launch {
            gameRepository.persistenceError.collect { error ->
                if (error != null) _uiState.update { it.copy(errorMessage = error) }
            }
        }
    }

    fun onCompanyNameChanged(value: String) = update { copy(companyName = value, errorMessage = null) }
    fun onBrandNameChanged(value: String) = update { copy(brandName = value, errorMessage = null) }
    fun onInitialCapitalChanged(value: String) = update { copy(initialCapitalMillions = value, errorMessage = null) }
    fun onStrategicProfileChanged(value: StrategicProfile) = update { copy(strategicProfile = value, errorMessage = null) }
    fun onTargetSegmentChanged(value: MarketSegment) = update { copy(targetSegment = value, errorMessage = null) }
    fun onStartScenarioChanged(value: PlayerStartScenario) = update {
        copy(
            startScenario = value,
            initialCapitalMillions = (value.recommendedCapitalMajorUnits / 1_000_000L).toString(),
            errorMessage = null
        )
    }
    fun onDirectorChanged(value: DirectorArchetype?) = update { copy(directorArchetype = value, errorMessage = null) }

    fun loadSavedGame(saveId: String) {
        if (_uiState.value.loadingSaveId != null) return
        viewModelScope.launch {
            update { copy(loadingSaveId = saveId, errorMessage = null) }
            try {
                requireNotNull(gameRepository.load(saveId)) { "Сохранение больше не существует." }
                update { copy(loadingSaveId = null) }
                eventsChannel.send(NewGameEvent.Loaded)
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                update {
                    copy(
                        loadingSaveId = null,
                        errorMessage = exception.message ?: "Не удалось загрузить сохранение."
                    )
                }
            }
        }
    }

    fun deleteSavedGame(saveId: String) {
        if (_uiState.value.deletingSaveId != null) return
        viewModelScope.launch {
            update { copy(deletingSaveId = saveId, errorMessage = null) }
            try {
                gameRepository.delete(saveId)
                update { copy(deletingSaveId = null) }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                update {
                    copy(
                        deletingSaveId = null,
                        errorMessage = exception.message ?: "Не удалось удалить сохранение."
                    )
                }
            }
        }
    }

    fun createGame() {
        val current = _uiState.value
        if (current.companyName.isBlank()) {
            update { copy(errorMessage = "Укажите название компании.") }
            return
        }
        if (current.brandName.isBlank()) {
            update { copy(errorMessage = "Укажите название бренда.") }
            return
        }
        val capitalMillions = current.initialCapitalMillions.toLongOrNull()
        if (capitalMillions == null || capitalMillions <= 0L) {
            update { copy(errorMessage = "Начальный капитал должен быть положительным числом в миллионах USD.") }
            return
        }

        viewModelScope.launch {
            update { copy(isCreating = true, errorMessage = null) }
            try {
                val capitalMajorUnits = Math.multiplyExact(capitalMillions, 1_000_000L)
                createNewGame(
                    NewGameConfig(
                        companyName = current.companyName,
                        brandName = current.brandName,
                        strategicProfile = current.strategicProfile,
                        targetSegment = current.targetSegment,
                        initialCapitalMajorUnits = capitalMajorUnits,
                        directorArchetype = current.directorArchetype,
                        worldSeed = Random.nextLong(),
                        startScenario = current.startScenario
                    )
                )
                update { copy(isCreating = false) }
                eventsChannel.send(NewGameEvent.Created)
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: ArithmeticException) {
                update { copy(isCreating = false, errorMessage = "Указанный размер капитала слишком велик.") }
            } catch (exception: IllegalArgumentException) {
                update {
                    copy(
                        isCreating = false,
                        errorMessage = exception.message ?: "Не удалось создать новую игру."
                    )
                }
            } catch (exception: Exception) {
                update {
                    copy(
                        isCreating = false,
                        errorMessage = "Не удалось создать новую игру. Повторите попытку."
                    )
                }
            }
        }
    }

    private inline fun update(crossinline reducer: NewGameUiState.() -> NewGameUiState) {
        _uiState.update { it.reducer() }
    }
}
