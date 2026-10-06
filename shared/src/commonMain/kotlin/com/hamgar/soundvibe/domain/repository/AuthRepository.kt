package com.hamgar.soundvibe.domain.repository

import com.hamgar.soundvibe.domain.model.AuthState
import kotlinx.coroutines.flow.StateFlow

/**
 * The app's one source of truth for "is there an account behind this session".
 *
 * Signing in is not a precondition for using SoundVibe — the library, the player and the
 * stats all work on files that are already on the phone. An account only buys the social
 * half: friends, and letting them hear what you are playing. So nothing here is consulted
 * until the user reaches for one of those.
 */
interface AuthRepository {

    val authState: StateFlow<AuthState>

    /** Reads any stored session on startup, moving [AuthState] off `Unknown`. */
    suspend fun restore()

    /**
     * Re-runs [restore] when the startup one failed only because the store's Keystore was
     * temporarily unavailable — a device restarted and was opened before being unlocked once.
     * Called when the app returns to the foreground, so a reboot does not cost a sign-in for
     * someone who stayed signed in everywhere else. A no-op when there is nothing retryable.
     */
    suspend fun retryRestore()

    suspend fun register(username: String, email: String, password: String)

    suspend fun login(email: String, password: String)

    /** Revokes the session server-side where possible, and locally always. */
    suspend fun logout()

    /**
     * A currently valid access token, refreshing it first if needed.
     *
     * Every call to signaling — opening a broadcast, tuning in — needs one, and access tokens
     * only live about 15 minutes, so anything long-running has to ask again rather than hold
     * on to the first one it got.
     *
     * @return null when there is no session, or when the refresh token is no longer accepted.
     *   In the second case the user has already been signed out by the time this returns.
     */
    suspend fun accessToken(): String?
}
