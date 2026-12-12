package com.hanyumock.hsk

import android.app.Application
import com.hanyumock.hsk.di.AppContainer

/** Application class hosting the app-wide dependency container and notification channels. */
class HanyuMockApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this).apply {
            examNotifier.createChannels()
        }
    }
}
