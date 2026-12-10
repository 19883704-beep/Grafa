package com.example

import android.app.Application
import com.example.di.AppContainer

class GrafenoApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.supervisor.installCrashGuard()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (::container.isInitialized) {
            container.thumbnailSandbox.onTrimMemory(level)
        }
    }
}
