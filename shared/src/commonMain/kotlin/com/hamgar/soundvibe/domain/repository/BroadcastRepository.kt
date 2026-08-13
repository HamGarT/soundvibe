package com.hamgar.soundvibe.domain.repository

import kotlinx.coroutines.flow.StateFlow

/** What happened when the user asked to go live. */
sealed interface BroadcastOutcome {
    data object Started : BroadcastOutcome

    /** Signed out. Friends have to know whose stream it is, so this one needs an account. */
    data object NeedsAccount : BroadcastOutcome

    /** The device has no Opus encoder. Nothing the user can do about it. */
    data object Unsupported : BroadcastOutcome

    data class Failed(val message: String) : BroadcastOutcome
}

/**
 * Sharing what you are playing, so friends can tune in.
 *
 * Starting is *not* the same as anyone listening: it opens the socket and begins encoding, and
 * whether a friend joins is their business. It also costs battery and mobile data for as long
 * as it runs, which is why it is a thing the user switches on rather than something that
 * happens whenever music plays.
 */
interface BroadcastRepository {
    val isBroadcasting: StateFlow<Boolean>

    /** False when the device cannot encode Opus — the control should hide entirely. */
    val isSupported: Boolean

    /** The last error that ended a broadcast, for the screen to show. Null when nothing failed. */
    val lastError: StateFlow<String?>

    suspend fun start(): BroadcastOutcome
    fun stop()
}
