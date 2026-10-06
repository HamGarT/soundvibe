package com.hamgar.soundvibe.data.repository

import com.hamgar.soundvibe.data.auth.SessionStorage
import com.hamgar.soundvibe.data.auth.StoredSession
import com.hamgar.soundvibe.data.remote.auth.AuthApi
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

/**
 * Stands in for soundvibe-core over a [MockEngine], rather than faking [AuthApi] itself.
 *
 * The point is that the real request bodies, the real JSON parsing and the real status-code to
 * error mapping all run — those are exactly the places an auth client breaks, and faking the
 * API interface would skip all three.
 */
class FakeAuthBackend(
    private val refreshRejected: Boolean = false,
    private val refreshUnavailable: Boolean = false,
    private val logoutFails: Boolean = false,
) {

    var refreshCalls = 0
        private set

    var lastRegisteredUsername: String? = null
        private set

    val api: AuthApi by lazy { AuthApi(httpClient(), BASE_URL) }

    private fun httpClient(): HttpClient {
        val engine = MockEngine { request ->
            val jsonHeaders = headersOf("Content-Type", ContentType.Application.Json.toString())

            when (request.url.encodedPath) {
                "/auth/register" -> {
                    lastRegisteredUsername = request.readField("username")
                    respond(authBody(username = lastRegisteredUsername ?: "hamer"), HttpStatusCode.OK, jsonHeaders)
                }

                "/auth/login" -> respond(authBody(), HttpStatusCode.OK, jsonHeaders)

                "/auth/refresh" -> {
                    refreshCalls++
                    when {
                        refreshRejected -> respondError(HttpStatusCode.Unauthorized)
                        refreshUnavailable -> respondError(HttpStatusCode.ServiceUnavailable)
                        else -> respond(
                            authBody(accessToken = "refreshed-access"),
                            HttpStatusCode.OK,
                            jsonHeaders,
                        )
                    }
                }

                "/auth/logout" ->
                    if (logoutFails) respondError(HttpStatusCode.InternalServerError)
                    else respond("{}", HttpStatusCode.OK, jsonHeaders)

                else -> respondError(HttpStatusCode.NotFound)
            }
        }

        return HttpClient(engine) {
            install(ContentNegotiation) {
                json(Json { ignoreUnknownKeys = true; explicitNulls = false })
            }
        }
    }

    /** Pulls one field out of the serialized request body, to assert on what was actually sent. */
    private fun io.ktor.client.request.HttpRequestData.readField(name: String): String? {
        val text = (body as? TextContent)?.text.orEmpty()
        return Regex("\"$name\"\\s*:\\s*\"([^\"]*)\"").find(text)?.groupValues?.getOrNull(1)
    }

    private fun authBody(
        username: String = "hamer",
        accessToken: String = "fresh-access",
    ) = """
        {
          "user": {
            "id": "11111111-1111-1111-1111-111111111111",
            "username": "$username",
            "display_name": "Hamer",
            "share_default": "all_friends"
          },
          "tokens": {
            "access_token": "$accessToken",
            "refresh_token": "fresh-refresh",
            "token_type": "Bearer",
            "expires_in": 900
          }
        }
    """.trimIndent()

    private companion object {
        const val BASE_URL = "http://core.test"
    }
}

/** Keeps the session in memory and records what the repository did to it. */
class FakeSessionStore(
    initial: StoredSession?,
    var locked: Boolean = false,
) : SessionStorage {

    var saved: StoredSession? = initial
        private set

    var cleared = false
        private set

    // The same latch as the real store: set when a load fails on a locked Keystore, cleared
    // once the load succeeds or the credential is saved/cleared. It survives unlocking, which
    // is exactly what lets a foreground retry succeed afterwards.
    private var retryable = false

    override suspend fun load(): StoredSession? {
        if (locked) {
            retryable = true
            return null
        }
        val current = saved
        if (current != null) retryable = false
        return current
    }

    override suspend fun canRetryLoad(): Boolean = retryable

    override suspend fun save(session: StoredSession) {
        saved = session
        cleared = false
        locked = false
        retryable = false
    }

    override suspend fun clear() {
        saved = null
        cleared = true
        locked = false
        retryable = false
    }
}

fun authRepository(
    backend: FakeAuthBackend = FakeAuthBackend(),
    store: SessionStorage = FakeSessionStore(null),
) = AuthRepositoryImpl(backend.api, store)
