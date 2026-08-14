package com.hamgar.soundvibe.data.remote.friends

import com.hamgar.soundvibe.core.common.logDebug
import com.hamgar.soundvibe.core.network.Server
import com.hamgar.soundvibe.domain.repository.AuthRepository
import io.ktor.client.HttpClient
import io.ktor.client.plugins.websocket.webSocketSession
import io.ktor.client.request.header
import io.ktor.http.HttpHeaders
import io.ktor.websocket.Frame
import io.ktor.websocket.close
import io.ktor.websocket.readText
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.json.Json

/**
 * Receives who is listening, pushed by `signaling` as it changes.
 *
 * The listening half of presence: hosts announce on their own socket, and this is where the
 * server sends the result — already crossed with the user's friend list and already filtered
 * by permission, so anything that arrives here is safe to show.
 *
 * **The client never sends anything.** What a listener may see is decided by their friendships
 * and each host's permissions, never by something the client claims about itself, so there is
 * no message it could usefully send.
 *
 * Collecting the flow opens the socket; cancelling closes it. That makes the connection follow
 * whoever is watching — the friends screen collects it while it is on show and drops it on the
 * way out, and nothing holds a socket open for a screen nobody is looking at.
 */
class ActiveHostsSocket(
    private val httpClient: HttpClient,
    private val auth: AuthRepository,
) {

    /**
     * Emits the full active list every time it changes.
     *
     * Always the whole list, never a delta. The list is a handful of friends at most, and a
     * client that had to apply deltas would drift out of step the first time one was missed —
     * with no way to notice it had.
     *
     * Reconnects on its own with a backoff. A phone loses its connection constantly (a tunnel,
     * a lift, a handover) and presence that stopped updating after the first hiccup would be
     * worse than the polling this replaces.
     */
    fun updates(): Flow<List<ActiveHostDto>> = flow {
        var attempt = 0

        while (true) {
            val token = auth.accessToken()
            if (token == null) {
                // Signed out, or the refresh failed. Nothing to subscribe to; wait rather than
                // hammering the endpoint with a request that cannot succeed.
                delay(RETRY_MAX_MS)
                continue
            }

            try {
                logDebug(LOG, "opening ${Server.subscribeUrl}")
                val session = httpClient.webSocketSession(Server.subscribeUrl) {
                    header(HttpHeaders.Authorization, "Bearer $token")
                }
                logDebug(LOG, "connected")
                attempt = 0

                try {
                    for (frame in session.incoming) {
                        // Text only. The server sends nothing else, and a binary frame here
                        // would mean it is not the server we think it is.
                        if (frame !is Frame.Text) continue

                        val envelope = runCatching {
                            json.decodeFromString<ActiveHostsEnvelope>(frame.readText())
                        }.getOrNull()

                        if (envelope == null) {
                            // A payload we cannot read is not worth dropping the connection
                            // over: the next push is a full list and would put us right.
                            logDebug(LOG, "unreadable update, ignoring")
                            continue
                        }

                        logDebug(LOG, "update: ${envelope.hosts.size} active")
                        emit(envelope.hosts)
                    }
                } finally {
                    session.close()
                }
            } catch (t: Throwable) {
                logDebug(LOG, "failed: ${t::class.simpleName}: ${t.message}")
            }

            // Backing off matters more than usual here: signaling authenticates every attempt
            // against core, so a phone reconnecting in a loop would put that load on the one
            // service everything else depends on.
            attempt++
            delay(retryDelayMs(attempt))
        }
    }

    private fun retryDelayMs(attempt: Int): Long {
        var delayMs = RETRY_BASE_MS
        repeat(attempt - 1) {
            delayMs *= 2
            if (delayMs >= RETRY_MAX_MS) return RETRY_MAX_MS
        }
        return delayMs
    }

    private companion object {
        /** Grep for this in logcat to see whether pushes are arriving. */
        const val LOG = "[soundvibe-presence]"

        const val RETRY_BASE_MS = 1_000L
        const val RETRY_MAX_MS = 30_000L

        val json = Json { ignoreUnknownKeys = true }
    }
}
