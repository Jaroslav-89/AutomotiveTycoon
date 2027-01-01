package com.jaroapps.automotivetycoon.feature.newgame.data

import com.jaroapps.automotivetycoon.core.domain.model.GameState
import com.jaroapps.automotivetycoon.feature.newgame.domain.repository.GameRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Temporary adapter for the first new-game flow. Replaced by Room persistence
 * when the complete save schema and migrations are introduced.
 */
class InMemoryGameRepository : GameRepository {
    private val _currentGame = MutableStateFlow<GameState?>(null)
    override val currentGame = _currentGame.asStateFlow()

    override suspend fun save(state: GameState) {
        _currentGame.value = state
    }
}
