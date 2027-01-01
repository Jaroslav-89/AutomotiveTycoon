package com.jaroapps.automotivetycoon.feature.newgame.domain.repository

import com.jaroapps.automotivetycoon.core.domain.model.GameState
import kotlinx.coroutines.flow.StateFlow

/**
 * Current single-player game state. Persistence can replace the in-memory
 * adapter without changing game creation or presentation contracts.
 */
interface GameRepository {
    val currentGame: StateFlow<GameState?>

    suspend fun save(state: GameState)
}
