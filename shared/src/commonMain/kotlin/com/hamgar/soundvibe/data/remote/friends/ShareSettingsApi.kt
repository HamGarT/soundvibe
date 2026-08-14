package com.hamgar.soundvibe.data.remote.friends

import com.hamgar.soundvibe.domain.repository.AuthRepository
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.patch
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Who is allowed to hear what this user is playing.
 *
 * Two halves of one setting, and they live at different endpoints in core because they are
 * different shapes: the mode is a column on the user (`PATCH /users/me`), and the per-friend
 * exceptions are their own table (`/permissions/exceptions`).
 *
 * The exceptions mean opposite things depending on the mode, which is the part worth knowing
 * before touching this:
 *
 * - Mode `all_friends` — an exception with `excluded = true` **blocks** that friend.
 * - Mode `selected_only` — an exception with `excluded = false` **allows** that friend.
 *
 * So the same row flips meaning with the mode, and core's permission check already reads it
 * that way. Nothing here re-implements that decision; this only stores what the user picked.
 */
class ShareSettingsApi(
    private val httpClient: HttpClient,
    private val baseUrl: String,
    private val auth: AuthRepository,
) {

    /** The current mode, read off the user's own profile. */
    suspend fun shareMode(): String? {
        val token = auth.accessToken() ?: return null
        val response = httpClient.get("$baseUrl/users/me") {
            header("Authorization", "Bearer $token")
        }
        if (!response.status.isSuccess()) return null
        return response.body<ProfileDto>().shareDefault
    }

    /** @param mode one of `all_friends`, `selected_only`, `nobody`. */
    suspend fun setShareMode(mode: String): Boolean {
        val token = auth.accessToken() ?: return false
        val response = httpClient.patch("$baseUrl/users/me") {
            header("Authorization", "Bearer $token")
            contentType(ContentType.Application.Json)
            setBody(UpdateProfileBody(shareDefault = mode))
        }
        return response.status.isSuccess()
    }

    suspend fun exceptions(): List<ShareExceptionDto> {
        val token = auth.accessToken() ?: return emptyList()
        val response = httpClient.get("$baseUrl/permissions/exceptions") {
            header("Authorization", "Bearer $token")
        }
        if (!response.status.isSuccess()) return emptyList()
        return response.body<ShareExceptionsEnvelope>().exceptions
    }

    /**
     * Records an exception for one friend.
     *
     * @param excluded true blocks them under `all_friends`; false allows them under
     *   `selected_only`. Which one is meant depends on the mode in force — see the class doc.
     */
    suspend fun setException(friendId: String, excluded: Boolean): Boolean {
        val token = auth.accessToken() ?: return false
        val response = httpClient.put("$baseUrl/permissions/exceptions/$friendId") {
            header("Authorization", "Bearer $token")
            contentType(ContentType.Application.Json)
            setBody(SetExceptionBody(excluded = excluded))
        }
        return response.status.isSuccess()
    }

    /** Removes the exception, putting the friend back on whatever the mode says by default. */
    suspend fun clearException(friendId: String): Boolean {
        val token = auth.accessToken() ?: return false
        val response = httpClient.delete("$baseUrl/permissions/exceptions/$friendId") {
            header("Authorization", "Bearer $token")
        }
        return response.status.isSuccess()
    }
}

@Serializable
private data class ProfileDto(@SerialName("share_default") val shareDefault: String = "all_friends")

@Serializable
private data class UpdateProfileBody(@SerialName("share_default") val shareDefault: String)

@Serializable
private data class SetExceptionBody(val excluded: Boolean)

@Serializable
data class ShareExceptionDto(
    @SerialName("friend_id") val friendId: String,
    val username: String = "",
    @SerialName("display_name") val displayName: String? = null,
    val excluded: Boolean,
)

@Serializable
private data class ShareExceptionsEnvelope(val exceptions: List<ShareExceptionDto> = emptyList())
