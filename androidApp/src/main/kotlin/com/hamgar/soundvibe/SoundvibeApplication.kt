package com.hamgar.soundvibe

import android.app.Application
import com.hamgar.soundvibe.core.di.sharedModules
import com.hamgar.soundvibe.notification.PushNotifications
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin

class SoundvibeApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@SoundvibeApplication)
            modules(sharedModules)
        }

        // Before anything can be posted to them, so the user finds the switches in system
        // settings whether or not anything has arrived yet.
        PushNotifications.createChannels(this)
    }
}
