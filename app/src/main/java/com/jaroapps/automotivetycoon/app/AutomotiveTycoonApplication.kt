package com.jaroapps.automotivetycoon.app

import android.app.Application
import com.jaroapps.automotivetycoon.app.di.appModule
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin

class AutomotiveTycoonApplication : Application() {
    override fun onCreate() {
        super.onCreate()

        startKoin {
            androidContext(this@AutomotiveTycoonApplication)
            modules(appModule)
        }
    }
}
