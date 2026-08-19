package com.hamgar.soundvibe.core.navigation

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * A destination the platform wants opened, waiting for the Compose root to pick it up.
 *
 * It exists because the two ends do not meet: an Android notification arrives at an
 * `Activity` as an `Intent`, and the back stack lives in `App.kt` as Compose state. Passing
 * the route through `App()`'s parameters would cover a cold start but not a tap while the app
 * is already open — that arrives at `onNewIntent`, long after the composition was created.
 *
 * A one-slot mailbox rather than an event stream: only the newest destination matters, and it
 * is [consume]d rather than merely read, so a rotation does not navigate a second time.
 */
class PendingDeepLink {

    private val pending = MutableStateFlow<Route?>(null)

    val route: StateFlow<Route?> = pending.asStateFlow()

    /** Called by the platform layer — on Android, from `MainActivity`'s intent handling. */
    fun offer(destination: Route) {
        pending.value = destination
    }

    /** Takes the destination, leaving the slot empty so it is never navigated to twice. */
    fun consume(): Route? = pending.value?.also { pending.value = null }
}
