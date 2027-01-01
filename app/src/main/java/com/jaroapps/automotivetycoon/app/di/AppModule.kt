package com.jaroapps.automotivetycoon.app.di

import com.jaroapps.automotivetycoon.feature.headquarters.presentation.HeadquartersViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val appModule = module {
    viewModel { HeadquartersViewModel() }
}
