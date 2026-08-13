package com.hamgar.soundvibe.data.remote.auth

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Why a call to core failed, in the terms the UI has to react to. */
sealed interface AuthError {
    /** Wrong credentials, or a refresh token that expired or was revoked. */
    data object Rejected : AuthError

    /** The username or email is already taken. */
    data class Conflict(val message: String) : AuthError

    /** The server refused the input — too short a password, malformed email. */
    data class Invalid(val message: String, val fields: Map<String, String>) : AuthError

    /** Core is unreachable or broke. Worth retrying; not worth signing the user out. */
    data class Unavailable(val cause: String) : AuthError
}

class AuthException(val error: AuthError) : Exception(error.toString())

/**
 * The subset of soundvibe-core's auth surface the app needs.
 *
 * Deliberately thin: it speaks HTTP and nothing else. Deciding *when* to refresh, and what to
 * keep, belongs to the repository above it.
 */
class AuthApi(
    private val httpClient: HttpClient,
    private val baseUrl: String,
) {

    suspend fun register(username: String, email: String, password: String): AuthResponse =
        call("/auth/register", RegisterRequest(username = username, email = email, password = password))

    suspend fun login(email: String, password: String): AuthResponse =
        call("/auth/login", LoginRequest(email = email, password = password))

    suspend fun refresh(refreshToken: String): AuthResponse =
        call("/auth/refresh", RefreshRequest(refreshToken = refreshToken))

    /**
     * Revokes the refresh token server-side.
     *
     * Failures are swallowed on purpose: signing out locally must succeed even with no
     * network. The worst case is a token that stays valid until it expires, which is why the
     * local copy is destroyed regardless.
     */
    suspend fun logout(accessToken: String) {
        runCatching {
            httpClient.post(baseUrl + "/auth/logout") {
                header(HttpHeaders.Authorization, "Bearer $accessToken")
            }
        }
    }

    private suspend inline fun <reified T : Any> call(path: String, payload: T): AuthResponse {
        val response = try {
            httpClient.post(baseUrl + path) {
                contentType(ContentType.Application.Json)
                setBody(payload)
            }
        } catch (t: Throwable) {
            throw AuthException(AuthError.Unavailable(t.message ?: "no se pudo contactar al servidor"))
        }

        if (response.status.isSuccess()) {
            return try {
                response.body()
            } catch (t: Throwable) {
                throw AuthException(AuthError.Unavailable("respuesta ilegible: ${t.message}"))
            }
        }

        // Core answers with a stable {"error": {code, message, fields}} shape on every path,
        // so the failure can be read the same way regardless of which endpoint it came from.
        val body = runCatching { response.body<ErrorEnvelope>() }.getOrNull()
        val message = body?.error?.message ?: "error ${response.status.value}"

        throw AuthException(
            when (response.status) {
                HttpStatusCode.Unauthorized -> AuthError.Rejected
                HttpStatusCode.Conflict -> AuthError.Conflict(message)
                HttpStatusCode.UnprocessableEntity,
                HttpStatusCode.BadRequest,
                -> AuthError.Invalid(message, body?.error?.fields.orEmpty())

                else -> AuthError.Unavailable(message)
            },
        )
    }
}

@Serializable
data class AuthResponse(
    val user: UserPayload,
    val tokens: TokensPayload,
)

@Serializable
data class UserPayload(
    val id: String,
    val username: String,
    @SerialName("display_name") val displayName: String? = null,
    @SerialName("share_default") val shareDefault: String? = null,
)

@Serializable
data class TokensPayload(
    @SerialName("access_token") val accessToken: String,
    @SerialName("refresh_token") val refreshToken: String,
)

@Serializable
private data class RegisterRequest(
    val username: String,
    val email: String,
    val password: String,
)

@Serializable
private data class LoginRequest(
    val email: String,
    val password: String,
)

@Serializable
private data class RefreshRequest(
    @SerialName("refresh_token") val refreshToken: String,
)

@Serializable
private data class ErrorEnvelope(val error: ErrorBody) {
    @Serializable
    data class ErrorBody(
        val code: String = "",
        val message: String = "",
        val fields: Map<String, String> = emptyMap(),
    )
}
