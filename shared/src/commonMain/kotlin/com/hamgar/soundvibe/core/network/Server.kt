package com.hamgar.soundvibe.core.network

import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

/**
 * Where the backend lives.
 *
 * Two services, deliberately: `soundvibe-core` owns identity, friendships and who is allowed
 * to hear whom; `signaling` owns rooms and carries the audio. The app talks to both, and core
 * is the one that issues the access token signaling checks.
 */
object Server {

    // HTTPS, not plain HTTP: Android blocks cleartext traffic by default since API 28, so an
    // http:// host would need a network-security exception — and a bearer token has no
    // business crossing the network in the clear anyway.
    //
    // One environment for now, so debug builds talk to the same backend as everything else.
    // Worth splitting per build type once there is a staging deployment to split towards.
    const val CORE_BASE_URL = "https://sv-api.combiyki.lat"
    private const val SIGNALING_BASE_URL = "https://sv-signaling.combiyki.lat"

    private val signalingWebSocketBase: String
        get() = SIGNALING_BASE_URL.replace("https://", "wss://").replace("http://", "ws://")

    /** Where a host pushes its encoded audio. See signaling's `GET /rooms/broadcast`. */
    val broadcastUrl: String get() = "$signalingWebSocketBase/rooms/broadcast"

    /**
     * Where a host announces what it is playing. See signaling's `GET /rooms/presence`.
     *
     * A separate socket from [broadcastUrl], and not an accident: audio is published only once
     * somebody tunes in, so a host listening alone has no audio socket open at all. Presence
     * riding that socket would leave exactly the people worth tuning into invisible.
     */
    val presenceUrl: String get() = "$signalingWebSocketBase/rooms/presence"

    /**
     * Where a listener receives who is active, pushed as it changes. See `GET /rooms/subscribe`.
     *
     * The other half of [presenceUrl]: hosts announce there, listeners are told here. Both
     * directions are permission-filtered server-side, so this carries the same content as
     * [activeUrl] without the client having to ask for it.
     */
    val subscribeUrl: String get() = "$signalingWebSocketBase/rooms/subscribe"

    val joinUrl: String get() = "$SIGNALING_BASE_URL/rooms/join"

    /**
     * Where a listener says they stopped listening. See signaling's `POST /rooms/leave`.
     *
     * Leaving has no event of its own anywhere else: the phone just disconnects from the room,
     * and signaling only notices by asking the SFU who is still there — every ten seconds,
     * behind a thirty-second grace. Without this call the host sits on LIVE, uploading audio
     * to nobody, for the better part of a minute after the last listener left.
     */
    val leaveUrl: String get() = "$SIGNALING_BASE_URL/rooms/leave"

    /** Friends listening right now, already filtered by who is allowed to hear them. */
    val activeUrl: String get() = "$SIGNALING_BASE_URL/rooms/active"
}

/**
 * One HTTP client for the process.
 *
 * The engine is whichever one is on the platform's classpath — OkHttp on Android, Darwin on
 * iOS — so nothing here is platform-specific.
 */
fun soundvibeHttpClient(): HttpClient = HttpClient {
    install(ContentNegotiation) {
        json(
            Json {
                // The server keeps adding fields the app does not know about yet; failing to
                // parse a login response over an unread field would be a self-inflicted outage.
                ignoreUnknownKeys = true
                explicitNulls = false
            },
        )
    }

    // Required by BroadcastClient. Installed centrally so a broadcast cannot fail at runtime
    // on a client that merely forgot the plugin.
    install(WebSockets)

    install(HttpTimeout) {
        requestTimeoutMillis = 15_000
        connectTimeoutMillis = 10_000
        // No socket timeout: a broadcast is a long-lived connection that is quiet by nature
        // whenever the host pauses, and killing it for that would be wrong.
    }
}
