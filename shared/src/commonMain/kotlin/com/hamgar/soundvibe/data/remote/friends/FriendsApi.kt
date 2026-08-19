package com.hamgar.soundvibe.data.remote.friends

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import com.hamgar.soundvibe.domain.repository.AuthRepository
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Why a friends call failed, in the terms the UI has to react to. */
sealed interface FriendsError {
    /** No such handle. */
    data object NotFound : FriendsError

    /** Already friends, or a request is already pending between the two. */
    data class AlreadyExists(val message: String) : FriendsError

    /** The server refused it — adding yourself, a malformed id. */
    data class Invalid(val message: String) : FriendsError

    /** The session is gone. The caller should send the user back to sign in. */
    data object Unauthorized : FriendsError

    data class Unavailable(val cause: String) : FriendsError
}

class FriendsException(val error: FriendsError) : Exception(error.toString())

/**
 * soundvibe-core's friendship surface.
 *
 * Every call needs a fresh access token, so one is fetched per request rather than held —
 * they last about fifteen minutes and a friends screen can sit open far longer than that.
 */
class FriendsApi(
    private val httpClient: HttpClient,
    private val baseUrl: String,
    private val auth: AuthRepository,
) {

    /** Resolves a handle to a profile. The `@` is not part of the username. */
    suspend fun findByHandle(handle: String): PublicProfileDto {
        val username = handle.removePrefix("@").trim().lowercase()
        return request { token ->
            httpClient.get("$baseUrl/users/$username") { header("Authorization", "Bearer $token") }
        }
    }

    suspend fun listFriends(): List<FriendDto> =
        request<FriendsEnvelope> { token ->
            httpClient.get("$baseUrl/friendships") { header("Authorization", "Bearer $token") }
        }.friends

    suspend fun pendingRequests(): List<PendingRequestDto> =
        request<RequestsEnvelope> { token ->
            httpClient.get("$baseUrl/friendships/requests/pending") {
                header("Authorization", "Bearer $token")
            }
        }.requests

    /** The ones this user sent and nobody answered yet. Cancelling them is [reject]. */
    suspend fun sentRequests(): List<PendingRequestDto> =
        request<RequestsEnvelope> { token ->
            httpClient.get("$baseUrl/friendships/requests/sent") {
                header("Authorization", "Bearer $token")
            }
        }.requests

    suspend fun sendRequest(userId: String): FriendshipDto =
        request { token ->
            httpClient.post("$baseUrl/friendships/requests") {
                header("Authorization", "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody(SendRequestBody(addresseeId = userId))
            }
        }

    suspend fun accept(friendshipId: String): FriendshipDto =
        request { token ->
            httpClient.post("$baseUrl/friendships/$friendshipId/accept") {
                header("Authorization", "Bearer $token")
            }
        }

    suspend fun reject(friendshipId: String) {
        requestNoContent { token ->
            httpClient.post("$baseUrl/friendships/$friendshipId/reject") {
                header("Authorization", "Bearer $token")
            }
        }
    }

    suspend fun remove(friendshipId: String) {
        requestNoContent { token ->
            httpClient.delete("$baseUrl/friendships/$friendshipId") {
                header("Authorization", "Bearer $token")
            }
        }
    }

    private suspend inline fun <reified T : Any> request(
        // noinline because it is handed on to execute(); suspend because the calls it wraps
        // are suspending HTTP requests.
        noinline call: suspend (String) -> io.ktor.client.statement.HttpResponse,
    ): T {
        val response = execute(call)
        return try {
            response.body()
        } catch (t: Throwable) {
            throw FriendsException(FriendsError.Unavailable("respuesta ilegible: ${t.message}"))
        }
    }

    private suspend fun requestNoContent(call: suspend (String) -> io.ktor.client.statement.HttpResponse) {
        execute(call)
    }

    private suspend fun execute(
        call: suspend (String) -> io.ktor.client.statement.HttpResponse,
    ): io.ktor.client.statement.HttpResponse {
        // A null token means the session is gone — refresh already failed and signed the user
        // out — so there is no point making the call at all.
        val token = auth.accessToken() ?: throw FriendsException(FriendsError.Unauthorized)

        val response = try {
            call(token)
        } catch (t: Throwable) {
            throw FriendsException(FriendsError.Unavailable(t.message ?: "sin conexion"))
        }

        if (response.status.isSuccess()) return response

        val message = runCatching { response.body<ErrorEnvelope>().error.message }.getOrNull().orEmpty()
        throw FriendsException(
            when (response.status) {
                HttpStatusCode.NotFound -> FriendsError.NotFound
                HttpStatusCode.Conflict -> FriendsError.AlreadyExists(message)
                HttpStatusCode.Unauthorized -> FriendsError.Unauthorized
                HttpStatusCode.BadRequest,
                HttpStatusCode.UnprocessableEntity,
                -> FriendsError.Invalid(message)

                else -> FriendsError.Unavailable(message.ifBlank { "error ${response.status.value}" })
            },
        )
    }
}

@Serializable
data class PublicProfileDto(
    val id: String,
    val username: String,
    @SerialName("display_name") val displayName: String? = null,
    @SerialName("avatar_url") val avatarUrl: String? = null,
)

@Serializable
data class FriendDto(
    @SerialName("friendship_id") val friendshipId: String,
    @SerialName("user_id") val userId: String,
    val username: String,
    @SerialName("display_name") val displayName: String? = null,
    @SerialName("avatar_url") val avatarUrl: String? = null,
    /**
     * The last track this friend shared, or null.
     *
     * Null covers two cases the client must not tell apart: they never shared anything, and
     * this user is not allowed to see it. The server omits the field either way — a "you
     * cannot see this" marker would leak the very fact it is hiding.
     */
    @SerialName("last_played") val lastPlayed: LastPlayedDto? = null,
)

@Serializable
data class LastPlayedDto(
    val title: String,
    val artist: String = "",
    val album: String = "",
    /** ISO-8601 with an offset, as Go's encoding/json writes time.Time. */
    @SerialName("played_at") val playedAt: String,
)

@Serializable
data class PendingRequestDto(
    @SerialName("friendship_id") val friendshipId: String,
    @SerialName("user_id") val userId: String,
    val username: String,
    @SerialName("display_name") val displayName: String? = null,
    @SerialName("avatar_url") val avatarUrl: String? = null,
)

@Serializable
data class FriendshipDto(val id: String, val status: String)

@Serializable
private data class SendRequestBody(@SerialName("addressee_id") val addresseeId: String)

@Serializable
private data class FriendsEnvelope(val friends: List<FriendDto> = emptyList())

@Serializable
private data class RequestsEnvelope(val requests: List<PendingRequestDto> = emptyList())

@Serializable
private data class ErrorEnvelope(val error: Body) {
    @Serializable
    data class Body(val code: String = "", val message: String = "")
}
