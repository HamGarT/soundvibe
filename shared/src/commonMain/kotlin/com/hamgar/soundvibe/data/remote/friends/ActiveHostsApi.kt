package com.hamgar.soundvibe.data.remote.friends

import com.hamgar.soundvibe.core.network.Server
import com.hamgar.soundvibe.domain.repository.AuthRepository
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Who is broadcasting right now, and the token needed to listen to one of them.
 *
 * Talks to `signaling`, not core: core owns permissions, but only signaling knows who has a
 * live stream open — presence lives with the relay that holds the sockets. The list is already
 * filtered by permission server-side, so anything returned here is safe to show.
 */
class ActiveHostsApi(
    private val httpClient: HttpClient,
    private val auth: AuthRepository,
) {

    /** Friends broadcasting right now that this user is allowed to hear. */
    suspend fun activeHosts(): List<ActiveHostDto> {
        val token = auth.accessToken() ?: return emptyList()

        val response = httpClient.get(Server.activeUrl) {
            header("Authorization", "Bearer $token")
        }
        if (!response.status.isSuccess()) return emptyList()
        return response.body<ActiveHostsEnvelope>().hosts
    }

    /**
     * Asks for a token to join [hostId]'s room.
     *
     * Returns null when the permission was refused or the session is gone — both leave the
     * user unable to listen, and neither is worth a crash.
     */
    suspend fun joinToken(hostId: String): RoomTokenDto? {
        val token = auth.accessToken() ?: return null

        val response = httpClient.post(Server.joinUrl) {
            header("Authorization", "Bearer $token")
            contentType(ContentType.Application.Json)
            setBody(JoinBody(hostId = hostId))
        }
        if (!response.status.isSuccess()) return null
        return response.body<RoomTokenDto>()
    }

    /**
     * Tells signaling this user stopped listening to [hostId].
     *
     * Best-effort by design, and the caller must not wait on the outcome: the user has already
     * left as far as this phone is concerned, and the only thing riding on the call is how
     * quickly the *host* stops uploading. When it fails, signaling works it out from the SFU
     * within about forty seconds, which is exactly where things were before this existed.
     */
    suspend fun leave(hostId: String) {
        val token = auth.accessToken() ?: return
        httpClient.post(Server.leaveUrl) {
            header("Authorization", "Bearer $token")
            contentType(ContentType.Application.Json)
            setBody(JoinBody(hostId = hostId))
        }
    }
}

@Serializable
data class ActiveHostDto(
    @SerialName("host_id") val hostId: String,
    val username: String,
    @SerialName("display_name") val displayName: String? = null,
    @SerialName("avatar_url") val avatarUrl: String? = null,
    val room: String,

    /**
     * What they are playing, when they have said so.
     *
     * Defaulted rather than required: a host whose audio is flowing but whose presence socket
     * dropped is still listed — being active is what enables the button — and it arrives with
     * these blank. Older builds of signaling omit them entirely, which the same defaults cover.
     */
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    @SerialName("duration_ms") val durationMs: Long = 0L,
    /** Where the host was at their last announcement, not now: these arrive seconds apart. */
    @SerialName("position_ms") val positionMs: Long = 0L,
    @SerialName("album_art_uri") val albumArtUri: String = "",
    @SerialName("is_playing") val isPlaying: Boolean = true,
)

@Serializable
data class RoomTokenDto(
    @SerialName("livekit_url") val livekitUrl: String,
    val token: String,
    val room: String,
)

@Serializable
private data class JoinBody(@SerialName("host_id") val hostId: String)

/** Shared with [ActiveHostsSocket]: the polled endpoint and the pushed one send the same shape. */
@Serializable
internal data class ActiveHostsEnvelope(val hosts: List<ActiveHostDto> = emptyList())
