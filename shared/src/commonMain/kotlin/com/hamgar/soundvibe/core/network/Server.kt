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

    // TODO: point these at the VPS before shipping. Left as localhost so a debug build cannot
    //  quietly talk to production, and so the emulator's 10.0.2.2 alias is the obvious edit.
    const val CORE_BASE_URL = "http://10.0.2.2:8091"
    private const val SIGNALING_BASE_URL = "http://10.0.2.2:8092"

    /** Where a host pushes its encoded audio. See signaling's `GET /rooms/broadcast`. */
    val broadcastUrl: String
        get() = SIGNALING_BASE_URL.replace("https://", "wss://").replace("http://", "ws://") +
            "/rooms/broadcast"

    val joinUrl: String get() = "$SIGNALING_BASE_URL/rooms/join"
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
