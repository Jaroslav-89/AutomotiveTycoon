package com.jaroapps.automotivetycoon.app.di

import com.jaroapps.automotivetycoon.feature.headquarters.presentation.HeadquartersViewModel
import com.jaroapps.automotivetycoon.feature.newgame.data.InMemoryGameRepository
import com.jaroapps.automotivetycoon.feature.newgame.domain.factory.NewGameFactory
import com.jaroapps.automotivetycoon.feature.newgame.domain.repository.GameRepository
import com.jaroapps.automotivetycoon.feature.newgame.domain.usecase.CreateNewGameUseCase
import com.jaroapps.automotivetycoon.feature.newgame.presentation.NewGameViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val appModule = module {
    single<GameRepository> { InMemoryGameRepository() }
    single { NewGameFactory() }
    factory { CreateNewGameUseCase(get(), get()) }

    viewModel { HeadquartersViewModel(get()) }
    viewModel { NewGameViewModel(get()) }
}
