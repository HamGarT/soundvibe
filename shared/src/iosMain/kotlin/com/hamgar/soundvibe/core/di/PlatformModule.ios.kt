package com.hamgar.soundvibe.core.di

import com.hamgar.soundvibe.data.local.database.DatabaseDriverFactory
import com.hamgar.soundvibe.data.mediasource.MediaFileScanner
import com.hamgar.soundvibe.data.player.AudioPlayer
import com.hamgar.soundvibe.core.permissions.PermissionController
import org.koin.core.module.Module
import org.koin.dsl.module

actual val platformModule: Module = module {
    single { MediaFileScanner() }
    single { AudioPlayer() }
    single { PermissionController() }
    single { DatabaseDriverFactory() }
}
