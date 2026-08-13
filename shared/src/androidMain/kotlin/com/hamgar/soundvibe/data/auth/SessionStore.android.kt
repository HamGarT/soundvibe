package com.hamgar.soundvibe.data.auth

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * Stores the session in `EncryptedSharedPreferences`, whose key is held by the Android
 * Keystore — so the refresh token is not sitting in readable XML in the app's data directory.
 *
 * Plain `SharedPreferences` or DataStore would be simpler, but a 30-day credential deserves
 * better than plaintext on a device that might be rooted, backed up, or handed to somebody
 * else.
 */
actual class SessionStore(context: Context) : SessionStorage {

    private val appContext = context.applicationContext

    // Built lazily and defensively: creating the master key touches the Keystore, which can
    // fail on devices with a broken or reset keystore. A crash here would take down an app
    // that works perfectly well signed out.
    private val preferences: SharedPreferences? by lazy {
        runCatching {
            val masterKey = MasterKey.Builder(appContext)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()

            EncryptedSharedPreferences.create(
                appContext,
                FILE_NAME,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
            )
        }.getOrNull()
    }

    override fun load(): StoredSession? {
        val prefs = preferences ?: return null
        return runCatching {
            val accessToken = prefs.getString(KEY_ACCESS, null) ?: return null
            val refreshToken = prefs.getString(KEY_REFRESH, null) ?: return null
            val accountId = prefs.getString(KEY_ACCOUNT_ID, null) ?: return null
            val username = prefs.getString(KEY_USERNAME, null) ?: return null

            StoredSession(
                accessToken = accessToken,
                refreshToken = refreshToken,
                accountId = accountId,
                username = username,
                displayName = prefs.getString(KEY_DISPLAY_NAME, null),
            )
        }.getOrNull()
    }

    override fun save(session: StoredSession) {
        val prefs = preferences ?: return
        prefs.edit()
            .putString(KEY_ACCESS, session.accessToken)
            .putString(KEY_REFRESH, session.refreshToken)
            .putString(KEY_ACCOUNT_ID, session.accountId)
            .putString(KEY_USERNAME, session.username)
            .putString(KEY_DISPLAY_NAME, session.displayName)
            .apply()
    }

    override fun clear() {
        preferences?.edit()?.clear()?.apply()
    }

    private companion object {
        const val FILE_NAME = "soundvibe_session"
        const val KEY_ACCESS = "access_token"
        const val KEY_REFRESH = "refresh_token"
        const val KEY_ACCOUNT_ID = "account_id"
        const val KEY_USERNAME = "username"
        const val KEY_DISPLAY_NAME = "display_name"
    }
}
