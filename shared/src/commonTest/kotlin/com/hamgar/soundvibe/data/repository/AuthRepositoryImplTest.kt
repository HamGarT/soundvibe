package com.hamgar.soundvibe.data.repository

import com.hamgar.soundvibe.data.auth.StoredSession
import com.hamgar.soundvibe.domain.model.AuthState
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Covers the parts that decide whether a user stays signed in: what happens on startup, and
 * what a rejected refresh token does. Getting the second one wrong is the difference between
 * "sign in again" and "the social features are permanently broken and you cannot tell why".
 *
 * The API is faked rather than mocked over HTTP — see [FakeAuthBackend] in the same package.
 */
class AuthRepositoryImplTest {

    @Test
    fun `starts unknown so nothing is gated before storage is read`() {
        // SignedOut would be a lie until the store has actually been consulted, and the UI
        // would flash a login prompt at a user who is signed in.
        val repository = authRepository()

        assertIs<AuthState.Unknown>(repository.authState.value)
    }

    @Test
    fun `restores a stored session on startup`() = runTest {
        val store = FakeSessionStore(storedSession())
        val repository = authRepository(store = store)

        repository.restore()

        val state = repository.authState.value
        assertIs<AuthState.SignedIn>(state)
        assertEquals("hamer", state.account.username)
        assertEquals("@hamer", state.account.handle)
    }

    @Test
    fun `restores to signed out when there is nothing stored`() = runTest {
        val repository = authRepository(store = FakeSessionStore(null))

        repository.restore()

        assertIs<AuthState.SignedOut>(repository.authState.value)
    }

    @Test
    fun `a startup restore that only failed on a locked keystore is redone on foreground`() = runTest {
        // A device rebooted and opened before being unlocked once keeps its Keystore closed:
        // the blob is on disk, but load() cannot read it yet.
        val store = FakeSessionStore(storedSession(), locked = true)
        val repository = authRepository(store = store)
        repository.restore()

        assertIs<AuthState.SignedOut>(repository.authState.value)
        assertTrue(store.canRetryLoad(), "el fallo es retryable")

        store.locked = false
        repository.retryRestore()

        assertIs<AuthState.SignedIn>(repository.authState.value)
        assertTrue(!store.cleared, "la sesion nunca se borro, solo no se podia leer")
    }

    @Test
    fun `foreground retry is a no-op for an ordinary sign-out`() = runTest {
        val repository = authRepository(store = FakeSessionStore(null))

        repository.restore()
        repository.retryRestore()

        assertIs<AuthState.SignedOut>(repository.authState.value)
    }

    @Test
    fun `login persists the session so it survives a relaunch`() = runTest {
        val store = FakeSessionStore(null)
        val repository = authRepository(store = store)

        repository.login("hamer@test.soundvibe", "password-de-test-1234")

        assertIs<AuthState.SignedIn>(repository.authState.value)
        assertEquals("hamer", store.saved?.username)
        assertTrue(store.saved?.refreshToken?.isNotBlank() == true)
    }

    @Test
    fun `register strips the @ users type in front of a handle`() = runTest {
        // People read handles as "@hamer" and will type them back that way.
        val backend = FakeAuthBackend()
        val repository = authRepository(backend = backend)

        repository.register("@hamer", "hamer@test.soundvibe", "password-de-test-1234")

        assertEquals("hamer", backend.lastRegisteredUsername)
    }

    @Test
    fun `reuses the access token instead of refreshing on every call`() = runTest {
        val backend = FakeAuthBackend()
        val repository = authRepository(backend = backend)
        repository.login("hamer@test.soundvibe", "password-de-test-1234")

        repeat(5) { repository.accessToken() }

        assertEquals(0, backend.refreshCalls, "un token recien emitido no necesita refrescarse")
    }

    @Test
    fun `refreshes a session restored from disk, whose age is unknown`() = runTest {
        // The app may have been closed for a week; the stored access token is likely dead.
        val backend = FakeAuthBackend()
        val repository = authRepository(backend = backend, store = FakeSessionStore(storedSession()))
        repository.restore()

        repository.accessToken()

        assertEquals(1, backend.refreshCalls)
    }

    @Test
    fun `signs out when the refresh token is rejected`() = runTest {
        // Expired, revoked, or logged out from another device. Keeping a dead session would
        // fail every social action with no way for the user to recover.
        val backend = FakeAuthBackend(refreshRejected = true)
        val store = FakeSessionStore(storedSession())
        val repository = authRepository(backend = backend, store = store)
        repository.restore()

        val token = repository.accessToken()

        assertNull(token)
        assertIs<AuthState.SignedOut>(repository.authState.value)
        assertTrue(store.cleared, "las credenciales muertas no deberian quedar en el disco")
    }

    @Test
    fun `keeps the session when core is merely unreachable`() = runTest {
        // A network blip is not a revoked credential. Signing the user out for it would be a
        // self-inflicted logout every time the subway goes underground.
        val backend = FakeAuthBackend(refreshUnavailable = true)
        val store = FakeSessionStore(storedSession())
        val repository = authRepository(backend = backend, store = store)
        repository.restore()

        val token = repository.accessToken()

        assertEquals("stored-access", token)
        assertIs<AuthState.SignedIn>(repository.authState.value)
        assertTrue(!store.cleared)
    }

    @Test
    fun `logout clears local credentials even when the server call fails`() = runTest {
        val backend = FakeAuthBackend(logoutFails = true)
        val store = FakeSessionStore(storedSession())
        val repository = authRepository(backend = backend, store = store)
        repository.restore()

        repository.logout()

        assertIs<AuthState.SignedOut>(repository.authState.value)
        assertTrue(store.cleared)
    }

    private fun storedSession() = StoredSession(
        accessToken = "stored-access",
        refreshToken = "stored-refresh",
        accountId = "11111111-1111-1111-1111-111111111111",
        username = "hamer",
        displayName = "Hamer",
    )
}
