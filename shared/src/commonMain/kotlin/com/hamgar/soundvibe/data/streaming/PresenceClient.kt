package com.hamgar.soundvibe.data.streaming

import com.hamgar.soundvibe.core.common.logDebug
import io.ktor.client.HttpClient
import io.ktor.client.plugins.websocket.webSocketSession
import io.ktor.client.request.header
import io.ktor.http.HttpHeaders
import io.ktor.websocket.Frame
import io.ktor.websocket.close
import io.ktor.websocket.readText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * What the host is playing, as signaling expects it on the wire.
 *
 * Everything except [title] is allowed to be blank. The library is built from the tags of
 * local files, which are patchy more often than not, and a title with no artist still beats
 * showing a friend as listening to nothing.
 */
@Serializable
data class PresenceUpdate(
    val title: String,
    val artist: String = "",
    val album: String = "",
    @kotlinx.serialization.SerialName("duration_ms") val durationMs: Long = 0L,
    @kotlinx.serialization.SerialName("position_ms") val positionMs: Long = 0L,
    @kotlinx.serialization.SerialName("album_art_uri") val albumArtUri: String = "",
    @kotlinx.serialization.SerialName("is_playing") val isPlaying: Boolean = true,
)

/**
 * An order from `signaling` to the host's phone.
 *
 * The socket carries traffic both ways for one reason: the phone must not uplink audio until
 * somebody is actually listening, and only the server knows when that happens. This is how it
 * says so — over the connection that is already open because the user is sharing.
 */
sealed interface PresenceCommand {
    /** Somebody tuned in. Start publishing audio. */
    data object StartBroadcast : PresenceCommand

    /** The last listener left. Stop, and stop paying for the uplink. */
    data object StopBroadcast : PresenceCommand

    /**
     * Who is listening right now, as user ids.
     *
     * Always the whole audience, never a delta: it is a handful of ids, and a client applying
     * differences would drift the first time one went missing with no way to notice.
     */
    data class Listeners(val ids: List<String>) : PresenceCommand

    companion object {
        fun from(envelope: CommandEnvelope): PresenceCommand? = when (envelope.type) {
            "start_broadcast" -> StartBroadcast
            "stop_broadcast" -> StopBroadcast
            "listeners" -> Listeners(envelope.listeners)
            else -> null
        }
    }
}

@Serializable
data class CommandEnvelope(
    val type: String = "",
    val listeners: List<String> = emptyList(),
)

/**
 * Tells `signaling` what this user is listening to, so friends can see it and tune in.
 *
 * One text WebSocket message per announcement — the mirror image of [BroadcastClient], which
 * carries binary audio frames on its own socket. They are deliberately two connections: audio
 * is published only when somebody is actually listening, because a phone uplinking to nobody
 * burns battery and mobile data for an audience that does not exist. Presence has to keep
 * working in exactly that gap, so it cannot ride the audio socket.
 *
 * Announcements are **conflated**: only the most recent one matters, and a queue of stale
 * "now playing" messages would be worse than useless if the network stalled — the friend
 * would watch the host's history replay in fast-forward once it recovered.
 */
class PresenceClient(
    private val httpClient: HttpClient,
    private val scope: CoroutineScope,
) {

    // CONFLATED rather than the audio client's DROP_OLDEST buffer: there is no value in the
    // announcement before last, so there is no reason to hold more than one.
    private val updates = Channel<PresenceUpdate>(capacity = Channel.CONFLATED)

    private var pump: Job? = null

    val isRunning: Boolean get() = pump != null

    /**
     * Opens the socket and starts announcing whatever [announce] queues.
     *
     * The access token goes in the handshake's `Authorization` header — signaling authenticates
     * before upgrading, so a bad token comes back as a plain 401 rather than a socket that
     * opens and closes immediately.
     */
    fun start(
        url: String,
        accessToken: String,
        onCommand: (PresenceCommand) -> Unit = {},
        onClosed: (Throwable?) -> Unit = {},
    ) {
        if (pump != null) return

        pump = scope.launch {
            var failure: Throwable? = null
            try {
                logDebug(LOG, "opening $url")
                val session = httpClient.webSocketSession(url) {
                    header(HttpHeaders.Authorization, "Bearer $accessToken")
                }
                logDebug(LOG, "connected")
                try {
                    // Reading runs alongside writing rather than after it: announcements go out
                    // whenever the track changes, and an order to start broadcasting cannot
                    // wait for the next one of those to be noticed. Somebody who taps Tune in
                    // would sit on silence for up to a heartbeat.
                    val reader = launch {
                        for (frame in session.incoming) {
                            if (frame !is Frame.Text) continue
                            val command = runCatching {
                                json.decodeFromString<CommandEnvelope>(frame.readText())
                            }.getOrNull() ?: continue

                            val parsed = PresenceCommand.from(command)
                            if (parsed == null) {
                                // An order this build does not know about. Ignored on purpose:
                                // the server may be newer than the app, and that is not a
                                // reason to drop a working connection.
                                logDebug(LOG, "unknown command '${command.type}', ignoring")
                                continue
                            }
                            logDebug(LOG, "command: ${command.type}")
                            onCommand(parsed)
                        }
                    }

                    try {
                        for (update in updates) {
                            if (!isActive) break
                            session.send(Frame.Text(json.encodeToString(update)))
                        }
                    } finally {
                        reader.cancel()
                    }
                } finally {
                    session.close()
                }
            } catch (t: Throwable) {
                failure = t
                logDebug(LOG, "failed: ${t::class.simpleName}: ${t.message}")
            } finally {
                logDebug(LOG, "closed")
                onClosed(failure)
            }
        }
    }

    /** Queues an announcement, replacing any not yet sent. Never blocks and never throws. */
    fun announce(update: PresenceUpdate) {
        updates.trySend(update)
    }

    /**
     * Closes the socket.
     *
     * Signaling drops the host from its active set as soon as the socket closes, so this is
     * what makes a friend disappear from the screen promptly when the app is closed rather
     * than lingering until the server's timeout catches up.
     */
    fun stop() {
        pump?.cancel()
        pump = null
    }

    private companion object {
        /** Grep for this in logcat to see whether presence actually reached signaling. */
        const val LOG = "[soundvibe-presence]"

        val json = Json {
            encodeDefaults = true
            ignoreUnknownKeys = true
        }
    }
}
