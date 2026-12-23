package com.hamgar.soundvibe.data.auth

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.hamgar.soundvibe.core.common.logDebug
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private const val LOG = "SessionStore"
private const val KEYSTORE = "AndroidKeyStore"
private const val KEY_ALIAS = "soundvibe_session_key"
private const val BLOB_PREF = "session_blob"
private const val GCM_TAG_BITS = 128

/**
 * A single DataStore file shared by every construction site. Declared at the top of the file
 * because the `preferencesDataStore` delegate caches on the Context it hangs off, and two
 * delegates with the same name would collide.
 */
private val Context.sessionDataStore by preferencesDataStore(name = "soundvibe_session")

/**
 * Stores the session as one AES-GCM blob in a DataStore preference, the key held by the
 * Android Keystore — so the refresh token is not sitting in readable XML (or a plain
 * DataStore file) in the app's data directory.
 *
 * Deliberately not `EncryptedSharedPreferences`. That library wraps the same Keystore crypto
 * but is deprecated and has known data-loss bugs on specific devices / ROMs — the exact class
 * of phone that signed users out on relaunch while preferences written by plain SQLDelight
 * survived. Encrypting one value ourselves keeps the same security (a `SecretKey` that never
 * leaves the Keystore) with far less surface area:
 *
 * - a single blob instead of a file of individually encrypted keys, so a partial-write of one
 *   entry cannot orphan the rest;
 * - `DataStore.edit`, which is transactional, where the old code relied on `apply()`'s
 *   asynchronous flush — a write the OS never completed read back as "no session";
 * - failures are logged instead of swallowed, so "signed out with no explanation" carries a
 *   trace.
 *
 * A corrupt or unreadable blob still signs the user out — the file is a standing credential
 * the app cannot act on — but the reason now reaches the logs.
 */
actual class SessionStore(context: Context) : SessionStorage {

    private val appContext = context.applicationContext

    // Set when the last [load] failed only because the Keystore was temporarily unavailable
    // (a device restarted and not yet unlocked), so a foreground retry knows there is
    // something worth re-reading instead of re-attempting an ordinary signed-out phone.
    private var retryable = false

    actual override suspend fun load(): StoredSession? {
        val blob = appContext.sessionDataStore.data.first()[BLOB_KEY]
        if (blob == null) {
            retryable = false
            return null
        }

        val key = try {
            getOrCreateKey()
        } catch (t: Throwable) {
            // Keystore unavailable — commonly because the device was rebooted and has not been
            // unlocked once since. The blob is still on disk; it just cannot be read yet.
            retryable = true
            logDebug(LOG, "keystore unavailable, session not restored: ${t.message}")
            return null
        }

        return try {
            Json.decodeFromString(StoredSession.serializer(), decrypt(key, blob))
                .also { retryable = false }
        } catch (t: Throwable) {
            // The blob is unreadable, or no longer decrypts (e.g. the device was restored from
            // a backup whose Keystore key did not travel). Sign out and log why. Retrying
            // later would only fail again, so the latch stays clear.
            retryable = false
            logDebug(LOG, "stored session could not be decrypted: ${t.message}")
            null
        }
    }

    actual override suspend fun canRetryLoad(): Boolean = retryable

    actual override suspend fun save(session: StoredSession) {
        val key = try {
            getOrCreateKey()
        } catch (t: Throwable) {
            logDebug(LOG, "keystore unavailable, session not persisted: ${t.message}")
            return
        }

        val blob = try {
            encrypt(key, Json.encodeToString(StoredSession.serializer(), session))
        } catch (t: Throwable) {
            logDebug(LOG, "could not encrypt the session: ${t.message}")
            return
        }

        try {
            appContext.sessionDataStore.edit { it[BLOB_KEY] = blob }
            retryable = false
        } catch (t: Throwable) {
            logDebug(LOG, "could not persist the session: ${t.message}")
        }
    }

    actual override suspend fun clear() {
        try {
            appContext.sessionDataStore.edit { it.remove(BLOB_KEY) }
            retryable = false
        } catch (t: Throwable) {
            logDebug(LOG, "could not clear the stored session: ${t.message}")
        }
    }

    /**
     * The Keystore key backing the blob, created on first use. A plain AES/GCM scheme — no
     * user authentication, no key validity window — so the credential survives app updates and
     * the key exists as soon as the phone is unlocked.
     */
    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build(),
        )
        return generator.generateKey()
    }

    private fun encrypt(key: SecretKey, value: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val ciphertext = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        // A fresh random IV per write, kept next to the ciphertext it was used for.
        return base64(cipher.iv) + ":" + base64(ciphertext)
    }

    private fun decrypt(key: SecretKey, blob: String): String {
        val separator = blob.indexOf(':')
        require(separator > 0) { "malformed session blob" }
        val iv = Base64.decode(blob.substring(0, separator), Base64.NO_WRAP)
        val ciphertext = Base64.decode(blob.substring(separator + 1), Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        return String(cipher.doFinal(ciphertext), Charsets.UTF_8)
    }

    private fun base64(bytes: ByteArray): String = Base64.encodeToString(bytes, Base64.NO_WRAP)

    private companion object {
        val BLOB_KEY = stringPreferencesKey(BLOB_PREF)
    }
}