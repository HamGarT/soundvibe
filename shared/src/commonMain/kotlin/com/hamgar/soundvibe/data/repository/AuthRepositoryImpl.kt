package com.hamgar.soundvibe.data.repository

import com.hamgar.soundvibe.data.auth.SessionStorage
import com.hamgar.soundvibe.data.auth.StoredSession
import com.hamgar.soundvibe.data.remote.auth.AuthApi
import com.hamgar.soundvibe.data.remote.auth.AuthError
import com.hamgar.soundvibe.data.remote.auth.AuthException
import com.hamgar.soundvibe.data.remote.auth.AuthResponse
import com.hamgar.soundvibe.domain.model.Account
import com.hamgar.soundvibe.domain.model.AuthState
import com.hamgar.soundvibe.domain.repository.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TimeSource

class AuthRepositoryImpl(
    private val api: AuthApi,
    private val store: SessionStorage,
) : AuthRepository {

    private val _authState = MutableStateFlow<AuthState>(AuthState.Unknown)
    override val authState: StateFlow<AuthState> = _authState.asStateFlow()

    // Guards the refresh, not just the field. Tuning in and starting a broadcast can both ask
    // for a token at once; without this they would each spend the same refresh token, and
    // whichever landed second would be rejected and sign the user out for no reason.
    private val refreshLock = Mutex()

    private var session: StoredSession? = null

    // When the current access token was obtained, so it can be reused until it is nearly
    // stale. Deliberately in memory only and deliberately monotonic: a wall clock the user can
    // change would make a token look fresh long after it expired. A session restored from disk
    // starts null, because there is no way to know how long the app was closed.
    private var accessTokenObtainedAt: TimeSource.Monotonic.ValueTimeMark? = null

    override suspend fun restore() {
        val stored = store.load()
        session = stored
        _authState.value = stored?.let { AuthState.SignedIn(it.toAccount()) } ?: AuthState.SignedOut
    }

    override suspend fun retryRestore() {
        // Only someone with no session and a store that says a credential is waiting on disk.
        // Re-restoring over a SignedIn state (a fresh login since) would be pointless churn,
        // and retrying an ordinary sign-out would do nothing but spin the DataStore.
        if (_authState.value !is AuthState.SignedOut) return
        if (!store.canRetryLoad()) return

        val stored = store.load()
        session = stored
        _authState.value = stored?.let { AuthState.SignedIn(it.toAccount()) } ?: AuthState.SignedOut
    }

    override suspend fun register(username: String, email: String, password: String) {
        // The server owns the rules — length, charset, uniqueness — and re-implementing them
        // here would only create a second opinion to keep in sync. The @ is stripped because
        // users will type the handle the way they read it.
        adopt(api.register(username.removePrefix("@").trim(), email.trim(), password))
    }

    override suspend fun login(email: String, password: String) {
        adopt(api.login(email.trim(), password))
    }

    override suspend fun logout() {
        val current = session
        session = null
        store.clear()
        _authState.value = AuthState.SignedOut

        // After the local state is already gone: the user asked to sign out, so it has to
        // happen whether or not the network agrees.
        current?.let { api.logout(it.accessToken) }
    }

    override suspend fun accessToken(): String? = refreshLock.withLock {
        val current = session ?: return null

        // Still comfortably inside its life: hand back the one already held rather than
        // spending a network round trip on every tune-in and broadcast.
        val obtainedAt = accessTokenObtainedAt
        if (obtainedAt != null && obtainedAt.elapsedNow() < ACCESS_TOKEN_REUSE_WINDOW) {
            return current.accessToken
        }

        try {
            val refreshed = api.refresh(current.refreshToken)
            adopt(refreshed)
            refreshed.tokens.accessToken
        } catch (e: AuthException) {
            when (e.error) {
                // The refresh token is gone for good — expired, revoked, or logged out
                // elsewhere. Signing out here is the honest outcome; leaving a dead session in
                // place would fail every social action with no way for the user to fix it.
                is AuthError.Rejected -> {
                    forgetSession()
                    null
                }

                // Core is down or unreachable. The session is probably still fine, so it is
                // kept and the stored access token is offered — it may have life left, and if
                // it does not the caller sees a failure it can retry.
                else -> current.accessToken
            }
        }
    }

    private suspend fun adopt(response: AuthResponse) {
        val stored = StoredSession(
            accessToken = response.tokens.accessToken,
            refreshToken = response.tokens.refreshToken,
            accountId = response.user.id,
            username = response.user.username,
            displayName = response.user.displayName,
        )
        session = stored
        store.save(stored)
        accessTokenObtainedAt = TimeSource.Monotonic.markNow()
        _authState.value = AuthState.SignedIn(stored.toAccount())
    }

    private suspend fun forgetSession() {
        session = null
        accessTokenObtainedAt = null
        store.clear()
        _authState.value = AuthState.SignedOut
    }

    private fun StoredSession.toAccount() = Account(
        id = accountId,
        username = username,
        displayName = displayName,
    )

    private companion object {
        /**
         * How long an access token is reused before refreshing.
         *
         * Core issues them for 15 minutes; stopping short of that leaves room for a slow
         * request to still be holding a valid token when it reaches the server.
         */
        val ACCESS_TOKEN_REUSE_WINDOW = 12.minutes
    }
}
