package com.hamgar.soundvibe.data.auth

/**
 * What has to survive the app being closed for the user to stay signed in.
 *
 * The refresh token is the sensitive half: it is valid for **30 days** and can be exchanged
 * for access tokens the whole time, so it is a standing credential rather than a session
 * detail. That is why [SessionStore] is platform-specific — this belongs in the Android
 * Keystore and the iOS Keychain, not in plain preferences.
 *
 * The access token lives ~15 minutes and is kept only to avoid a pointless refresh round trip
 * on launch.
 */
data class StoredSession(
    val accessToken: String,
    val refreshToken: String,
    val accountId: String,
    val username: String,
    val displayName: String?,
)

/**
 * Persists the signed-in session across launches.
 *
 * An interface rather than the platform class directly, so everything above it can be tested
 * without a Keystore — and so the iOS implementation can be swapped for a Keychain-backed one
 * without anything else noticing.
 *
 * Implementations must treat a read failure as "no session" rather than throwing: a corrupt or
 * unreadable keystore entry should sign the user out and let them sign back in, not stop the
 * app from starting — especially since the rest of the app works fine signed out.
 */
interface SessionStorage {
    fun load(): StoredSession?
    fun save(session: StoredSession)
    fun clear()
}

/** The platform's secure storage: Keystore-backed on Android, see [SessionStorage]. */
expect class SessionStore : SessionStorage
