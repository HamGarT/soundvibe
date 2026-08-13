package com.hamgar.soundvibe.data.streaming

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The buffer sits between two threads that cannot wait for each other, so its overflow and
 * underrun behaviour is not an edge case — it is what a listener hears the moment either side
 * hiccups. That is what these cover.
 */
class PcmRingBufferTest {

    private fun bytesOf(vararg values: Int) = ByteArray(values.size) { values[it].toByte() }

    @Test
    fun `reads back what was written, in order`() {
        val buffer = PcmRingBuffer(capacityBytes = 8)
        buffer.write(bytesOf(1, 2, 3, 4), 0, 4)

        val destination = ByteArray(4)
        val real = buffer.read(destination, 0, 4)

        assertEquals(4, real)
        assertContentEquals(bytesOf(1, 2, 3, 4), destination)
        assertEquals(0, buffer.available)
    }

    @Test
    fun `wraps around the end of the buffer`() {
        val buffer = PcmRingBuffer(capacityBytes = 8)
        buffer.write(bytesOf(1, 2, 3, 4, 5, 6), 0, 6)
        buffer.read(ByteArray(6), 0, 6)

        // Starts at index 6 and runs past the end into index 0.
        buffer.write(bytesOf(7, 8, 9, 10), 0, 4)

        val destination = ByteArray(4)
        assertEquals(4, buffer.read(destination, 0, 4))
        assertContentEquals(bytesOf(7, 8, 9, 10), destination)
    }

    @Test
    fun `overflow drops the oldest bytes, not the newest`() {
        // The whole point: a stalled stream must not put the listener permanently behind the
        // host. What survives is the most recent audio.
        val buffer = PcmRingBuffer(capacityBytes = 4)
        buffer.write(bytesOf(1, 2, 3, 4), 0, 4)
        buffer.write(bytesOf(5, 6), 0, 2)

        val destination = ByteArray(4)
        assertEquals(4, buffer.read(destination, 0, 4))
        assertContentEquals(bytesOf(3, 4, 5, 6), destination)
        assertEquals(2, buffer.droppedBytes)
    }

    @Test
    fun `a write larger than the whole buffer keeps only its tail`() {
        val buffer = PcmRingBuffer(capacityBytes = 4)
        buffer.write(bytesOf(1, 2, 3, 4, 5, 6, 7, 8, 9, 10), 0, 10)

        val destination = ByteArray(4)
        assertEquals(4, buffer.read(destination, 0, 4))
        assertContentEquals(bytesOf(7, 8, 9, 10), destination)
        assertEquals(6, buffer.droppedBytes)
    }

    @Test
    fun `underrun pads with silence and reports how much was real`() {
        // WebRTC always gets a full slice: returning short would stall its audio thread.
        val buffer = PcmRingBuffer(capacityBytes = 8)
        buffer.write(bytesOf(1, 2), 0, 2)

        val destination = ByteArray(6) { 9 }
        val real = buffer.read(destination, 0, 6)

        assertEquals(2, real)
        assertContentEquals(bytesOf(1, 2, 0, 0, 0, 0), destination)
        assertEquals(4, buffer.silenceBytes)
    }

    @Test
    fun `reading an empty buffer yields pure silence rather than stale audio`() {
        val buffer = PcmRingBuffer(capacityBytes = 8)
        buffer.write(bytesOf(1, 2, 3, 4), 0, 4)
        buffer.read(ByteArray(4), 0, 4)

        val destination = ByteArray(4) { 9 }
        assertEquals(0, buffer.read(destination, 0, 4))
        assertContentEquals(bytesOf(0, 0, 0, 0), destination)
    }

    @Test
    fun `read and write honour offsets into the caller's arrays`() {
        val buffer = PcmRingBuffer(capacityBytes = 8)
        buffer.write(bytesOf(9, 9, 1, 2, 3, 9), 2, 3)

        val destination = ByteArray(5) { 7 }
        assertEquals(3, buffer.read(destination, 1, 3))
        assertContentEquals(bytesOf(7, 1, 2, 3, 7), destination)
    }

    @Test
    fun `clear drops everything queued`() {
        val buffer = PcmRingBuffer(capacityBytes = 8)
        buffer.write(bytesOf(1, 2, 3, 4), 0, 4)
        buffer.clear()

        assertEquals(0, buffer.available)
        val destination = ByteArray(4) { 9 }
        assertEquals(0, buffer.read(destination, 0, 4))
        assertContentEquals(bytesOf(0, 0, 0, 0), destination)
    }

    @Test
    fun `stays consistent under concurrent producer and consumer`() {
        // The real pairing is ExoPlayer's audio thread against WebRTC's. This does not prove
        // the absence of races, but it does catch index corruption, which shows up as an
        // exception or as more bytes coming out than ever went in.
        val buffer = PcmRingBuffer(capacityBytes = 4096)
        val chunk = ByteArray(256) { 1 }
        val writes = 2_000

        val producer = Thread {
            repeat(writes) { buffer.write(chunk, 0, chunk.size) }
        }

        var realBytesRead = 0L
        val consumer = Thread {
            val destination = ByteArray(320)
            repeat(writes) { realBytesRead += buffer.read(destination, 0, destination.size) }
        }

        producer.start()
        consumer.start()
        producer.join(10_000)
        consumer.join(10_000)

        val written = writes.toLong() * chunk.size
        assertTrue(realBytesRead <= written, "salieron $realBytesRead bytes reales de $written escritos")
        assertEquals(written, realBytesRead + buffer.droppedBytes + buffer.available)
    }
}
