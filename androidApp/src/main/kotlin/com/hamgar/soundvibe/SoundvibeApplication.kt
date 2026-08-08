package com.hamgar.soundvibe

import android.app.Application
import com.hamgar.soundvibe.core.di.sharedModules
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin

class SoundvibeApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@SoundvibeApplication)
            modules(sharedModules)
        }
    }
}
