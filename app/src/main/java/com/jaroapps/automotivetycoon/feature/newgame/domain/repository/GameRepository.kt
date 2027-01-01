package com.jaroapps.automotivetycoon.feature.newgame.domain.repository

import com.jaroapps.automotivetycoon.core.domain.model.GameState
import kotlinx.coroutines.flow.StateFlow

data class GameSaveSummary(
    val saveId: String,
    val companyName: String,
    val year: Int,
    val quarter: Int,
    val updatedAtEpochMillis: Long,
    val isActive: Boolean
)

/**
 * Persistence boundary for independent game slots and the currently selected world.
 * Saving a new saveId creates a new slot; saving an existing saveId updates that slot.
 */
interface GameRepository {
    val currentGame: StateFlow<GameState?>
    val savedGames: StateFlow<List<GameSaveSummary>>
    val persistenceError: StateFlow<String?>

    suspend fun save(state: GameState)
    suspend fun load(saveId: String): GameState?
    suspend fun delete(saveId: String)
    suspend fun rename(saveId: String, newName: String)
}
