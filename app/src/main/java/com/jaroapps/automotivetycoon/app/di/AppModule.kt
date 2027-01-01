package com.jaroapps.automotivetycoon.app.di

import com.jaroapps.automotivetycoon.feature.headquarters.presentation.HeadquartersViewModel
import com.jaroapps.automotivetycoon.feature.newgame.data.InMemoryGameRepository
import com.jaroapps.automotivetycoon.feature.newgame.domain.factory.NewGameFactory
import com.jaroapps.automotivetycoon.feature.newgame.domain.repository.GameRepository
import com.jaroapps.automotivetycoon.feature.newgame.domain.usecase.CreateNewGameUseCase
import com.jaroapps.automotivetycoon.feature.newgame.presentation.NewGameViewModel
import com.jaroapps.automotivetycoon.feature.quarter.data.InMemoryManagementPlanningRepository
import com.jaroapps.automotivetycoon.feature.quarter.data.InMemoryQuarterReportRepository
import com.jaroapps.automotivetycoon.feature.quarter.domain.repository.ManagementPlanningRepository
import com.jaroapps.automotivetycoon.feature.quarter.domain.repository.QuarterReportRepository
import com.jaroapps.automotivetycoon.feature.quarter.domain.usecase.InitializeManagementPlanningSessionUseCase
import com.jaroapps.automotivetycoon.feature.quarter.domain.usecase.AdvanceQuarterUseCase
import com.jaroapps.automotivetycoon.feature.quarter.domain.usecase.ContinueToNextQuarterUseCase
import com.jaroapps.automotivetycoon.feature.quarter.domain.usecase.ReviewManagementProposalUseCase
import com.jaroapps.automotivetycoon.feature.quarter.presentation.ManagementPlanningViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val appModule = module {
    single<GameRepository> { InMemoryGameRepository() }
    single<ManagementPlanningRepository> { InMemoryManagementPlanningRepository() }
    single<QuarterReportRepository> { InMemoryQuarterReportRepository() }
    single { NewGameFactory() }
    factory { CreateNewGameUseCase(get(), get()) }
    factory { InitializeManagementPlanningSessionUseCase(get(), get()) }
    factory { ReviewManagementProposalUseCase(get(), get()) }
    factory { AdvanceQuarterUseCase(get(), get(), get()) }
    factory { ContinueToNextQuarterUseCase(get(), get(), get()) }

    viewModel { HeadquartersViewModel(get()) }
    viewModel { NewGameViewModel(get()) }
    viewModel { ManagementPlanningViewModel(get(), get(), get(), get(), get(), get(), get()) }
}
