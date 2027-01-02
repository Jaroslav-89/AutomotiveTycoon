package com.jaroapps.automotivetycoon.app.di

import androidx.room.Room
import com.jaroapps.automotivetycoon.feature.finance.domain.usecase.AcceptLoanOfferUseCase
import com.jaroapps.automotivetycoon.feature.finance.domain.usecase.RepayLoanEarlyUseCase
import com.jaroapps.automotivetycoon.feature.finance.presentation.LoansViewModel
import com.jaroapps.automotivetycoon.feature.headquarters.presentation.HeadquartersViewModel
import com.jaroapps.automotivetycoon.feature.market.presentation.MarketViewModel
import com.jaroapps.automotivetycoon.feature.operations.presentation.ProductionAssetsViewModel
import com.jaroapps.automotivetycoon.feature.products.presentation.ProductsViewModel
import com.jaroapps.automotivetycoon.feature.products.domain.usecase.StartVehicleDevelopmentProjectUseCase
import com.jaroapps.automotivetycoon.feature.products.domain.usecase.LaunchVehicleDevelopmentProjectUseCase
import com.jaroapps.automotivetycoon.feature.production.domain.usecase.AddProductionLineUseCase
import com.jaroapps.automotivetycoon.feature.production.domain.usecase.BuildFactoryUseCase
import com.jaroapps.automotivetycoon.feature.production.domain.usecase.SignManufacturingContractUseCase
import com.jaroapps.automotivetycoon.feature.newgame.domain.factory.NewGameFactory
import com.jaroapps.automotivetycoon.feature.newgame.domain.repository.GameRepository
import com.jaroapps.automotivetycoon.feature.newgame.domain.usecase.CreateNewGameUseCase
import com.jaroapps.automotivetycoon.feature.newgame.presentation.NewGameViewModel
import com.jaroapps.automotivetycoon.feature.persistence.data.RoomGameRepository
import com.jaroapps.automotivetycoon.feature.persistence.data.local.AutomotiveTycoonDatabase
import com.jaroapps.automotivetycoon.feature.persistence.data.snapshot.GamePersistenceCodec
import com.jaroapps.automotivetycoon.feature.quarter.domain.repository.ManagementPlanningRepository
import com.jaroapps.automotivetycoon.feature.quarter.domain.repository.QuarterReportRepository
import com.jaroapps.automotivetycoon.feature.quarter.domain.repository.QuarterResolutionPersistenceRepository
import com.jaroapps.automotivetycoon.feature.quarter.domain.usecase.InitializeManagementPlanningSessionUseCase
import com.jaroapps.automotivetycoon.feature.quarter.domain.usecase.AdvanceQuarterUseCase
import com.jaroapps.automotivetycoon.feature.quarter.domain.usecase.ContinueToNextQuarterUseCase
import com.jaroapps.automotivetycoon.feature.quarter.domain.usecase.ReviewManagementProposalUseCase
import com.jaroapps.automotivetycoon.feature.quarter.presentation.ManagementPlanningViewModel
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val appModule = module {
    single {
        Room.databaseBuilder(
            androidContext(),
            AutomotiveTycoonDatabase::class.java,
            "automotive_tycoon.db"
        ).build()
    }
    single { GamePersistenceCodec() }
    single { RoomGameRepository(get(), get()) }
    single<GameRepository> { get<RoomGameRepository>() }
    single<ManagementPlanningRepository> { get<RoomGameRepository>() }
    single<QuarterReportRepository> { get<RoomGameRepository>() }
    single<QuarterResolutionPersistenceRepository> { get<RoomGameRepository>() }

    single { NewGameFactory() }
    factory { CreateNewGameUseCase(get(), get()) }
    factory { InitializeManagementPlanningSessionUseCase(get(), get()) }
    factory { ReviewManagementProposalUseCase(get(), get()) }
    factory { AdvanceQuarterUseCase(get(), get(), get(), get()) }
    factory { ContinueToNextQuarterUseCase(get(), get(), get()) }
    factory { BuildFactoryUseCase(get()) }
    factory { AddProductionLineUseCase(get()) }
    factory { SignManufacturingContractUseCase(get()) }
    factory { StartVehicleDevelopmentProjectUseCase(get(), get()) }
    factory { LaunchVehicleDevelopmentProjectUseCase(get(), get()) }
    factory { AcceptLoanOfferUseCase(get()) }
    factory { RepayLoanEarlyUseCase(get()) }

    viewModel { HeadquartersViewModel(get()) }
    viewModel { NewGameViewModel(get(), get()) }
    viewModel { ManagementPlanningViewModel(get(), get(), get(), get(), get(), get(), get()) }
    viewModel { ProductionAssetsViewModel(get(), get(), get(), get()) }
    viewModel { ProductsViewModel(get(), get(), get(), get()) }
    viewModel { LoansViewModel(get(), get(), get()) }
    viewModel { MarketViewModel(get(), get(), get()) }
}
