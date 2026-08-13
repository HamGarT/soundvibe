package com.hamgar.soundvibe.data.streaming

import com.hamgar.soundvibe.core.common.logDebug
import io.ktor.client.HttpClient
import io.ktor.client.plugins.websocket.webSocketSession
import io.ktor.client.request.header
import io.ktor.http.HttpHeaders
import io.ktor.websocket.Frame
import io.ktor.websocket.close
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Ships encoded audio frames to `signaling`, which publishes them into the listener's room.
 *
 * One binary WebSocket message per Opus frame, forwarded by the server without decoding. The
 * phone deliberately never speaks WebRTC: doing so would mean going through Android's audio
 * device module, which always opens the microphone, and a music app that lights up the mic
 * indicator while broadcasting reads as spyware.
 *
 * [sendFrame] is called from the encoder's audio thread and must never block it, so frames go
 * through a small buffer that **drops the oldest** when the network cannot keep up — the same
 * bargain [PcmRingBuffer] makes, for the same reason: this is a live broadcast, and stale
 * audio is worth less than staying in sync.
 */
class BroadcastClient(
    private val httpClient: HttpClient,
    private val scope: CoroutineScope,
) {

    // The dropped frame arrives through onUndeliveredElement rather than trySend's result:
    // with DROP_OLDEST, trySend always reports success, because it evicts an old element
    // instead of refusing the new one. Counting the result would report zero drops forever.
    private val frames = Channel<ByteArray>(
        capacity = FRAME_BUFFER,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
        onUndeliveredElement = { dropped++ },
    )

    private var pump: Job? = null

    // Diagnostics only, and each has a single writer — dropped from whichever thread calls
    // sendFrame, sent from the pump coroutine. A reader on another thread may see a slightly
    // stale value, which is fine for a counter nothing branches on.
    private var dropped = 0L
    private var sent = 0L

    /**
     * Frames discarded because the socket could not keep up.
     *
     * Also counts whatever is still queued when [stop] cancels the pump, since those frames
     * never reach the listener either.
     */
    val droppedFrames: Long get() = dropped

    /** Frames handed to the socket. */
    val sentFrames: Long get() = sent

    /**
     * Opens the socket and starts forwarding whatever [sendFrame] queues.
     *
     * The access token goes in the handshake's `Authorization` header, which a native client
     * can set and a browser could not — signaling authenticates before upgrading so a bad
     * token comes back as a plain 401 rather than a socket that opens and immediately closes.
     */
    fun start(url: String, accessToken: String, onClosed: (Throwable?) -> Unit = {}) {
        if (pump != null) return

        pump = scope.launch {
            var failure: Throwable? = null
            try {
                // Logged because a broadcast that never connects is otherwise indistinguishable
                // from one nobody happened to listen to.
                logDebug(LOG, "opening $url")
                val session = httpClient.webSocketSession(url) {
                    header(HttpHeaders.Authorization, "Bearer $accessToken")
                }
                logDebug(LOG, "connected")
                try {
                    for (frame in frames) {
                        if (!isActive) break
                        session.send(Frame.Binary(fin = true, data = frame))
                        sent++
                        // Every ~10s at 20ms frames: enough to confirm audio is flowing
                        // without drowning the log.
                        if (sent % 500L == 0L) logDebug(LOG, "sent $sent frames, dropped $dropped")
                    }
                } finally {
                    session.close()
                }
            } catch (t: Throwable) {
                failure = t
                logDebug(LOG, "failed: ${t::class.simpleName}: ${t.message}")
            } finally {
                logDebug(LOG, "closed after $sent frames (dropped $dropped)")
                onClosed(failure)
            }
        }
    }

    /**
     * Queues one encoded frame.
     *
     * Never blocks and never throws: it runs on the encoder's thread, where stalling would be
     * heard as a gap in the broadcast. A frame that does not fit is dropped and counted.
     */
    fun sendFrame(frame: ByteArray) {
        if (frame.isEmpty()) return
        frames.trySend(frame)
    }

    /** Stops forwarding and closes the socket. */
    fun stop() {
        pump?.cancel()
        pump = null
    }

    companion object {
        /** Grep for this in logcat to see whether a broadcast actually reached signaling. */
        private const val LOG = "[soundvibe-broadcast]"

        /**
         * Frames held while the socket drains, at 20 ms each — about a second of audio.
         *
         * Enough to ride out an ordinary network stall without dropping anything; much more
         * and a recovering connection would deliver a burst of audio the listener has already
         * moved past.
         */
        const val FRAME_BUFFER = 50
    }
}
