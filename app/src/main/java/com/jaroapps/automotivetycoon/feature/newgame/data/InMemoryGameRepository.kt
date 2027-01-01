package com.jaroapps.automotivetycoon.feature.newgame.data

import com.jaroapps.automotivetycoon.core.domain.model.GameState
import com.jaroapps.automotivetycoon.feature.newgame.domain.repository.GameRepository
import com.jaroapps.automotivetycoon.feature.newgame.domain.repository.GameSaveSummary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Lightweight slot-aware adapter for deterministic unit tests. The app uses Room. */
class InMemoryGameRepository : GameRepository {
    private val slots = linkedMapOf<String, GameState>()
    private val slotNames = linkedMapOf<String, String>()
    private var activeSaveId: String? = null

    private val _currentGame = MutableStateFlow<GameState?>(null)
    override val currentGame = _currentGame.asStateFlow()

    private val _savedGames = MutableStateFlow<List<GameSaveSummary>>(emptyList())
    override val savedGames = _savedGames.asStateFlow()

    private val _persistenceError = MutableStateFlow<String?>(null)
    override val persistenceError = _persistenceError.asStateFlow()

    override suspend fun save(state: GameState) {
        slots[state.saveId] = state
        slotNames.putIfAbsent(
            state.saveId,
            state.companies.getValue(state.playerCompanyId).name
        )
        activeSaveId = state.saveId
        publish()
    }

    override suspend fun load(saveId: String): GameState? {
        val state = slots[saveId] ?: return null
        activeSaveId = saveId
        publish()
        return state
    }

    override suspend fun delete(saveId: String) {
        slots.remove(saveId)
        slotNames.remove(saveId)
        if (activeSaveId == saveId) {
            activeSaveId = slots.keys.lastOrNull()
        }
        publish()
    }

    override suspend fun rename(saveId: String, newName: String) {
        require(newName.isNotBlank()) { "Save name must not be blank." }
        require(slots.containsKey(saveId)) { "The selected save slot no longer exists." }
        slotNames[saveId] = newName.trim()
        publish()
    }

    private fun publish() {
        _currentGame.value = activeSaveId?.let(slots::get)
        _savedGames.value = slots.values.map { state ->
            GameSaveSummary(
                saveId = state.saveId,
                companyName = slotNames[state.saveId] ?: state.companies.getValue(state.playerCompanyId).name,
                year = state.calendar.year,
                quarter = state.calendar.quarter,
                updatedAtEpochMillis = 0L,
                isActive = state.saveId == activeSaveId
            )
        }
        _persistenceError.value = null
    }
}
