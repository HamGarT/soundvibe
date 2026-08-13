package com.hamgar.soundvibe.data.streaming

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respondOk
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The socket itself needs a server on the other end, so what is covered here is the queueing
 * contract that protects the encoder's audio thread: [BroadcastClient.sendFrame] must never
 * block and never throw, whatever the network is doing.
 */
class BroadcastClientTest {

    // The engine is never exercised — these tests never call start() — but the client needs
    // one to be constructed at all.
    private fun broadcastClient() = BroadcastClient(
        httpClient = HttpClient(MockEngine { respondOk() }),
        scope = CoroutineScope(Dispatchers.Default),
    )

    @Test
    fun `buffers frames before the socket is up rather than failing`() {
        // Frames can arrive while the socket is still opening. Dropping them would be fine;
        // throwing on the audio thread would not.
        val broadcast = broadcastClient()

        repeat(10) { broadcast.sendFrame(byteArrayOf(1, 2, 3)) }

        assertEquals(0L, broadcast.droppedFrames)
    }

    @Test
    fun `drops frames once the buffer is full instead of blocking`() {
        // Nothing is draining the channel, so everything past the buffer is dropped. The
        // encoder keeps running and the host stays in sync with the listener.
        val broadcast = broadcastClient()
        val overshoot = 20

        repeat(BroadcastClient.FRAME_BUFFER + overshoot) {
            broadcast.sendFrame(byteArrayOf(it.toByte()))
        }

        assertEquals(overshoot.toLong(), broadcast.droppedFrames)
    }

    @Test
    fun `ignores empty frames`() {
        val broadcast = broadcastClient()

        broadcast.sendFrame(ByteArray(0))

        assertEquals(0L, broadcast.droppedFrames)
        assertEquals(0L, broadcast.sentFrames)
    }
}
