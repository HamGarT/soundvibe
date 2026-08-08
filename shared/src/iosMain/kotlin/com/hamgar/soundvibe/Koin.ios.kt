package com.hamgar.soundvibe

import com.hamgar.soundvibe.core.di.sharedModules
import org.koin.core.context.startKoin

private var koinStarted = false

/** Called once from MainViewController(); Swift never touches Koin directly. */
fun initKoin() {
    if (koinStarted) return
    koinStarted = true
    startKoin {
        modules(sharedModules)
    }
}
