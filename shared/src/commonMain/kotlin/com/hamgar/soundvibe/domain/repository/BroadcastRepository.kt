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
 * Two states, and keeping them apart is the whole point:
 *
 * - [isSharing] is what the user decided. It means "let my friends see what I am playing and
 *   join if they want", and it is the only one the SHARE button sets. Nothing is visible to
 *   anybody while it is off.
 * - [isBroadcasting] is whether audio is actually going out, which the *server* decides by
 *   telling the phone that somebody tuned in. It costs battery and mobile data, so it lasts
 *   only as long as there is an audience.
 *
 * They used to be one thing, and that made sharing expensive: switching it on uplinked ~128
 * kbps continuously — about 58 MB an hour — whether anyone was listening or not. Being visible
 * is cheap; being heard is not, and only the second should wait for a reason.
 */
interface BroadcastRepository {
    /** What the user chose: whether friends may see this and join. */
    val isSharing: StateFlow<Boolean>

    /** Whether audio is leaving the phone right now, because somebody is listening. */
    val isBroadcasting: StateFlow<Boolean>

    /**
     * Who is listening, as user ids, straight from signaling.
     *
     * The phone cannot work this out for itself — it never joins the room, it only pushes audio
     * at it — so this is whatever the server last said. Empty while nobody is tuned in.
     */
    val listeners: StateFlow<List<String>>

    /**
     * Records the audience signaling just reported.
     *
     * An inbound setter on a repository is unusual, and it is here because the audience is
     * pushed rather than fetched: it arrives on the presence socket, which
     * [com.hamgar.soundvibe.data.streaming.PresenceAnnouncer] owns. Without this the state
     * would have to live in the announcer, where the screens cannot reach it.
     */
    fun onListenersChanged(ids: List<String>)

    /** False when the device cannot encode Opus — the control should hide entirely. */
    val isSupported: Boolean

    /** The last error that ended a broadcast, for the screen to show. Null when nothing failed. */
    val lastError: StateFlow<String?>

    /**
     * Turns sharing on or off. Off also stops any broadcast in progress.
     *
     * Deliberately not persisted across launches: the safe default for something that decides
     * who can see you is off, and a switch the user does not remember leaving on is exactly the
     * kind that leaks.
     *
     * Returns why it could not be switched on, so the screen can say so. The checks happen here
     * rather than when a listener finally arrives, because a user who taps SHARE while signed
     * out deserves to be told immediately and not to sit there being invisible for an hour.
     */
    suspend fun setSharing(enabled: Boolean): BroadcastOutcome

    /** Starts sending audio. Called when signaling says somebody tuned in, not by the UI. */
    suspend fun start(): BroadcastOutcome

    /** Stops sending audio. Sharing stays on, so friends still see the user. */
    fun stop()
}
