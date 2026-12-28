package com.lynxlock.app

import android.app.Application
import com.lynxlock.app.di.AppContainer

class LynxLockApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.initialize()
    }
}
