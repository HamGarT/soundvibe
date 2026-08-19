package com.hamgar.soundvibe.data.remote.push

import com.hamgar.soundvibe.domain.repository.AuthRepository
import io.ktor.client.HttpClient
import io.ktor.client.request.delete
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.serialization.Serializable

/**
 * Where this phone tells core it exists, so a friend going live can reach it.
 *
 * Only the token travels — no device name, no model. The server needs somewhere to send a
 * push and nothing else, and a music player has no business keeping an inventory of the
 * hardware people run it on.
 */
class DevicesApi(
    private val httpClient: HttpClient,
    private val baseUrl: String,
    private val auth: AuthRepository,
) {

    /**
     * Registers (or re-registers) this device's push token.
     *
     * Idempotent server-side, which is what lets the app call it on every start instead of
     * tracking whether it already did. Returns false rather than throwing: a token that did
     * not register costs notifications, and nothing else in the app should stop for that.
     */
    suspend fun register(token: String, platform: String): Boolean {
        val accessToken = auth.accessToken() ?: return false
        val response = httpClient.post("$baseUrl/devices") {
            header("Authorization", "Bearer $accessToken")
            contentType(ContentType.Application.Json)
            setBody(RegisterDeviceBody(token = token, platform = platform))
        }
        return response.status.isSuccess()
    }

    /**
     * Drops the token, which is what signing out has to do.
     *
     * The order matters at the call site: this needs the session that is about to be thrown
     * away, so it runs *before* the local credentials are cleared. Left behind, the token
     * would keep delivering one person's friends to whoever uses the phone next.
     */
    suspend fun unregister(token: String): Boolean {
        val accessToken = auth.accessToken() ?: return false
        val response = httpClient.delete("$baseUrl/devices/$token") {
            header("Authorization", "Bearer $accessToken")
        }
        return response.status.isSuccess()
    }
}

@Serializable
private data class RegisterDeviceBody(val token: String, val platform: String)
