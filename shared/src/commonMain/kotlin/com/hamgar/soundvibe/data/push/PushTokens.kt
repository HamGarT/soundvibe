package com.hamgar.soundvibe.data.push

/**
 * The platform's push token for this install.
 *
 * The seam is here rather than in the registrar because everything *around* the token —
 * when to register it, when to drop it, what to do when the session changes — is the same
 * on both platforms, and only the messaging SDK underneath is not.
 *
 * Android is FCM. iOS reports no token at all today: the social half of the app is
 * Android-only, and wiring APNs would mean an entitlement, a signing key and a second
 * server-side sender for a screen iOS users cannot open yet. The seam is what makes that a
 * one-file change later — see [com.hamgar.soundvibe.data.auth.SessionStore] for the same
 * deliberate gap.
 */
expect class PushTokens() {

    /** What to call this platform when registering: `android` or `ios`, as core's CHECK
     *  constraint spells them. */
    val platform: String

    /**
     * The current token, or null when the platform has none.
     *
     * Null is a normal answer, not a failure: Google Play services can be missing, the user
     * may have disabled the app's notifications, and iOS never has one.
     */
    suspend fun current(): String?

    /**
     * Forgets the token so the next [current] mints a fresh one.
     *
     * Sign-out uses it. Without it the same token comes back for the next account on this
     * phone, and the server would have to guess which of the two owns it.
     */
    suspend fun clear()
}
