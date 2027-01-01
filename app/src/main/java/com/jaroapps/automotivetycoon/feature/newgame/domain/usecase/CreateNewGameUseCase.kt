package com.jaroapps.automotivetycoon.feature.newgame.domain.usecase

import com.jaroapps.automotivetycoon.core.domain.model.GameState
import com.jaroapps.automotivetycoon.feature.newgame.domain.factory.NewGameFactory
import com.jaroapps.automotivetycoon.feature.newgame.domain.model.NewGameConfig
import com.jaroapps.automotivetycoon.feature.newgame.domain.repository.GameRepository

class CreateNewGameUseCase(
    private val gameRepository: GameRepository,
    private val newGameFactory: NewGameFactory
) {
    suspend operator fun invoke(config: NewGameConfig): GameState {
        val state = newGameFactory.create(config)
        gameRepository.save(state)
        return state
    }
}
