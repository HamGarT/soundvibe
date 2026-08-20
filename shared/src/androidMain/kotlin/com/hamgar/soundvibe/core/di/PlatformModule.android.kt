package com.hamgar.soundvibe.core.di

import com.hamgar.soundvibe.core.artwork.CoverImagePicker
import com.hamgar.soundvibe.core.background.BackgroundImagePicker
import com.hamgar.soundvibe.core.permissions.PermissionController
import com.hamgar.soundvibe.data.auth.SessionStorage
import com.hamgar.soundvibe.data.auth.SessionStore
import com.hamgar.soundvibe.data.local.database.DatabaseDriverFactory
import com.hamgar.soundvibe.data.mediasource.MediaFileDeleter
import com.hamgar.soundvibe.data.mediasource.MediaFileScanner
import com.hamgar.soundvibe.data.mediasource.MediaMetadataWriter
import com.hamgar.soundvibe.data.player.AudioPlayer
import com.hamgar.soundvibe.data.streaming.BroadcastController
import com.hamgar.soundvibe.data.streaming.TuneInController
import org.koin.core.module.Module
import org.koin.dsl.module

actual val platformModule: Module = module {
    single { MediaFileScanner(get()) }
    single { AudioPlayer(get()) }
    single { DatabaseDriverFactory(get()) }
    // Bound as the interface, not the concrete class: AuthRepositoryImpl asks for
    // SessionStorage so it can be faked in tests, and Koin resolves by declared type.
    single<SessionStorage> { SessionStore(get()) }
    // Taps the same AudioPlayer the user listens through — friends hear the decoded file, not
    // a microphone.
    single { BroadcastController(get(), get()) }
    single { TuneInController(get()) }

    // Built here on the application context, not handed in from MainActivity. They each need
    // an Activity for a system dialog, but only for the moment the dialog is raised, and they
    // pick that up through `attach` on every onCreate — see MediaConsentLauncher for why
    // holding the Activity itself was a bug.
    single { PermissionController(get()) }
    single { MediaFileDeleter(get()) }
    single { MediaMetadataWriter(get()) }
    single { BackgroundImagePicker(get()) }
    // A singleton for the same reason as the pickers around it: MainActivity re-attaches
    // it on every create, and a new instance per injection would leave most of them holding
    // a launcher belonging to a dead Activity.
    single { CoverImagePicker(get()) }
}
