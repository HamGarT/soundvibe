package com.hamgar.soundvibe.data.push

/**
 * No push on iOS yet, so there is no token to give.
 *
 * A deliberate gap rather than an oversight, and the same one [com.hamgar.soundvibe.data.auth.SessionStore]
 * documents: the social half of the app is Android-only today. Turning this on means an APNs
 * key, the push entitlement, and a second sender in soundvibe-core — none of which buys
 * anything while iOS users cannot open the Friends screen.
 *
 * Returning null keeps every caller on the path it already has to handle: a phone with
 * notifications switched off answers the same way.
 */
actual class PushTokens {
    actual val platform: String = "ios"
    actual suspend fun current(): String? = null
    actual suspend fun clear() = Unit
}
