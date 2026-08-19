package com.hamgar.soundvibe.data.push

import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

/**
 * The FCM registration token for this install.
 *
 * Both calls hit the network the first time and are cached by the SDK afterwards, so they go
 * on IO. Both are also flagged deprecated by the current Firebase SDK, which ships no
 * replacement in the artifact — `getToken`/`deleteToken` remain the only public way to reach
 * a registration token, so the warning is expected here.
 *
 * Neither ever throws out of here: no Google Play services, a device with notifications
 * turned off at the OS level, or a project misconfiguration all end up as "no token", which
 * the caller already has to handle for iOS anyway.
 */
actual class PushTokens {

    actual val platform: String = "android"

    actual suspend fun current(): String? = withContext(Dispatchers.IO) {
        runCatching { FirebaseMessaging.getInstance().token.await() }.getOrNull()
    }

    actual suspend fun clear(): Unit = withContext(Dispatchers.IO) {
        // Invalidates the token at Google, not just locally: any send to it from then on
        // comes back UNREGISTERED, which is how core learns to drop the row even when the
        // app never got to say so itself.
        runCatching { FirebaseMessaging.getInstance().deleteToken().await() }
        Unit
    }
}

/**
 * Bridges a Play services [com.google.android.gms.tasks.Task] to a coroutine.
 *
 * Hand-rolled rather than pulling in `kotlinx-coroutines-play-services` for two call sites —
 * the whole library is this function.
 */
private suspend fun <T> com.google.android.gms.tasks.Task<T>.await(): T =
    suspendCancellableCoroutine { continuation ->
        addOnCompleteListener { task ->
            val error = task.exception
            if (error != null) {
                continuation.resumeWith(Result.failure(error))
            } else {
                @Suppress("UNCHECKED_CAST")
                continuation.resume(task.result as T)
            }
        }
    }
