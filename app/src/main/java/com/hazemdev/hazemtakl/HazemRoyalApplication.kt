package com.hazemdev.hazemtakl

import android.app.Application
import com.hazemdev.hazemtakl.di.AppContainer

class HazemRoyalApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.notificationService.ensureChannel()
    }
}
