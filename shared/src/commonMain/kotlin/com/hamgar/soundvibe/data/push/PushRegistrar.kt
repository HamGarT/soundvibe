package com.hamgar.soundvibe.data.push

import com.hamgar.soundvibe.core.common.logDebug
import com.hamgar.soundvibe.data.remote.push.DevicesApi
import com.hamgar.soundvibe.domain.model.AuthState
import com.hamgar.soundvibe.domain.repository.AuthRepository
import com.hamgar.soundvibe.domain.repository.PushDeviceRegistry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private const val LOG = "PushRegistrar"

/**
 * Keeps core's idea of "where to reach this user" in step with who is signed in here.
 *
 * Built on the same principle as [com.hamgar.soundvibe.data.streaming.PresenceAnnouncer]: a
 * collector that lives as long as the process and watches auth, rather than something a
 * screen has to remember to call. Registration that hung off the Friends screen would never
 * happen for the user who signs in once and then only plays their own music — which is most
 * of them, and exactly the user a friend going live is worth telling.
 *
 * The two transitions it exists for:
 *
 * - **Signed in** — register the token. Every time, on every start, because the token can be
 *   rotated by the platform while the app is closed and there is no cheap way to know whether
 *   the server already has this one.
 * - **Signed out** — drop it, using the session that is on its way out. A token left behind
 *   would go on delivering one person's friends to whoever picks up the phone next, which is
 *   the worst thing this class could get wrong.
 *
 * `AuthState.Unknown` is deliberately ignored: it means stored credentials have not been read
 * yet, and treating it as signed out would unregister the device of a user who is signed in.
 */
class PushRegistrar(
    private val auth: AuthRepository,
    private val tokens: PushTokens,
    private val devices: DevicesApi,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) : PushDeviceRegistry {

    /**
     * Serialises the two operations against each other. Signing out while a registration is
     * in flight would otherwise be a race whose loser is a token nobody deletes.
     */
    private val mutex = Mutex()

    /** The token last handed to the server, so sign-out knows what to delete. */
    private var registered: String? = null

    init {
        scope.launch {
            auth.authState.collect { state ->
                when (state) {
                    is AuthState.SignedIn -> register()
                    AuthState.SignedOut -> unregister()
                    AuthState.Unknown -> Unit
                }
            }
        }
    }

    /**
     * Called by the platform when it mints a new token — on Android, `onNewToken`.
     *
     * The old token stops working the moment this arrives, so there is nothing to delete:
     * the server drops it on the first send that comes back UNREGISTERED.
     */
    fun onTokenRotated(token: String) {
        scope.launch {
            mutex.withLock {
                if (auth.authState.value !is AuthState.SignedIn) {
                    // Nothing to attach it to. The next sign-in registers whatever the
                    // current token is by then.
                    return@withLock
                }
                send(token)
            }
        }
    }

    private suspend fun register() {
        mutex.withLock {
            val token = tokens.current()
            if (token == null) {
                logDebug(LOG, "no push token on this platform — nothing to register")
                return@withLock
            }
            send(token)
        }
    }

    private suspend fun send(token: String) {
        val ok = runCatching { devices.register(token, tokens.platform) }.getOrElse { error ->
            // Never rethrown: this runs in a collector that has to survive to see the next
            // sign-in, and a failed registration costs notifications, not the session.
            logDebug(LOG, "could not register the push token: ${error.message}")
            false
        }
        if (ok) {
            registered = token
            logDebug(LOG, "push token registered")
        }
    }

    /**
     * Detaches this device from the account still signed in, then forgets the token.
     *
     * Two mechanisms, because one of them is not always available. Deleting the row is the
     * clean path and needs a live session, so [com.hamgar.soundvibe.domain.usecase.auth.LogoutUseCase]
     * calls this *before* clearing credentials. When the session is already gone — a refresh
     * token the server rejected, which signs the user out from under the app — the call fails
     * and [PushTokens.clear] carries it: dropping the token locally invalidates it at FCM, so
     * the next send comes back UNREGISTERED and core deletes the row itself.
     */
    override suspend fun unregisterCurrentDevice() {
        mutex.withLock { unregisterLocked() }
    }

    private suspend fun unregister() {
        mutex.withLock { unregisterLocked() }
    }

    private suspend fun unregisterLocked() {
        // Only a token this process actually registered. Asking the platform for one here
        // would *mint* a fresh token on a phone that had none — and then delete it, which is
        // work to arrive back where we started.
        val token = registered
        if (token != null) {
            runCatching { devices.unregister(token) }
                .onFailure { logDebug(LOG, "could not unregister the push token: ${it.message}") }
        }
        registered = null

        // Also locally, so the next account on this phone gets its own token instead of
        // inheriting one the server may still have on file.
        runCatching { tokens.clear() }
    }
}
