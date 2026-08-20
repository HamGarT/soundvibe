package com.hamgar.soundvibe.core.di

import com.hamgar.soundvibe.data.auth.SessionStorage
import com.hamgar.soundvibe.data.auth.SessionStore
import com.hamgar.soundvibe.data.local.database.DatabaseDriverFactory
import com.hamgar.soundvibe.data.streaming.BroadcastController
import com.hamgar.soundvibe.data.streaming.TuneInController
import com.hamgar.soundvibe.data.mediasource.MediaFileDeleter
import com.hamgar.soundvibe.data.mediasource.MediaFileScanner
import com.hamgar.soundvibe.data.mediasource.MediaMetadataWriter
import com.hamgar.soundvibe.data.player.AudioPlayer
import com.hamgar.soundvibe.core.artwork.CoverImagePicker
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
    single { CoverImagePicker() }
    // In-memory only for now, so a session does not survive relaunch here — see
    // SessionStore.ios for why that is deliberate rather than unfinished.
    single<SessionStorage> { SessionStore() }
    // Reports unsupported, which hides the share control — see BroadcastController.ios.
    single { BroadcastController() }
    single { TuneInController() }
}
