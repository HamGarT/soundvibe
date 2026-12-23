package com.hamgar.soundvibe.data.auth

/**
 * iOS keeps the session in memory only, so signing in does not survive relaunching the app.
 *
 * **This is a deliberate gap, not an oversight.** The right home for the refresh token here is
 * the Keychain, via `SecItemAdd`/`SecItemCopyMatching`. It is not implemented yet because the
 * social half of the app — broadcasting, tuning in, friends — is Android-only today, so there
 * is nothing on iOS to stay signed in *for*.
 *
 * The one thing this must never do is fall back to `NSUserDefaults`. That would put a 30-day
 * credential in a plist that is world-readable to anything with access to the app container
 * and is copied into unencrypted backups. Signing in again each launch is a mild annoyance;
 * leaking a standing credential is not.
 *
 * When iOS gains the streaming features, replace this with a Keychain-backed implementation
 * and the rest of the auth stack works unchanged — nothing above [SessionStore] knows where
 * the bytes live.
 */
actual class SessionStore : SessionStorage {

    private var session: StoredSession? = null

    actual override suspend fun load(): StoredSession? = session

    // In-memory only: nothing on disk to recover, so a restore can never be deferred.
    actual override suspend fun canRetryLoad(): Boolean = false

    actual override suspend fun save(session: StoredSession) {
        this.session = session
    }

    actual override suspend fun clear() {
        session = null
    }
}
