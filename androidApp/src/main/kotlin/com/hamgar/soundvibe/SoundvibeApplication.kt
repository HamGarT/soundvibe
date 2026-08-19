package com.hamgar.soundvibe

import android.app.Application
import com.hamgar.soundvibe.core.di.sharedModules
import com.hamgar.soundvibe.notification.FriendLiveNotifications
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin

class SoundvibeApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@SoundvibeApplication)
            modules(sharedModules)
        }

        // Before anything can be posted to it, so the user finds the switch in system
        // settings whether or not a friend has ever gone live yet.
        FriendLiveNotifications.createChannel(this)
    }
}
