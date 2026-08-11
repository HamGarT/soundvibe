package com.hamgar.soundvibe.core.di

import com.hamgar.soundvibe.data.local.database.DatabaseDriverFactory
import com.hamgar.soundvibe.data.mediasource.MediaFileDeleter
import com.hamgar.soundvibe.data.mediasource.MediaFileScanner
import com.hamgar.soundvibe.data.mediasource.MediaMetadataWriter
import com.hamgar.soundvibe.data.player.AudioPlayer
import com.hamgar.soundvibe.core.background.BackgroundImagePicker
import com.hamgar.soundvibe.core.permissions.PermissionController
import org.koin.core.module.Module
import org.koin.dsl.module

actual val platformModule: Module = module {
    single { MediaFileScanner() }
    // No Activity to wait for here, unlike Android — the sandbox is the app's own.
    single { MediaFileDeleter() }
    single { MediaMetadataWriter() }
    single { AudioPlayer() }
    single { PermissionController() }
    single { DatabaseDriverFactory() }
    single { BackgroundImagePicker() }
}
