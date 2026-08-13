package com.hamgar.soundvibe.data.streaming

import androidx.media3.common.C
import java.nio.ByteBuffer
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

/**
 * Covers the conversion into what WebRTC expects — 16-bit stereo — and the gate that keeps
 * the tap idle until somebody is actually listening.
 */
class PlayerAudioTapTest {

    private fun bytesOf(vararg values: Int) = ByteArray(values.size) { values[it].toByte() }

    private fun bufferOf(vararg values: Int): ByteBuffer = ByteBuffer.wrap(bytesOf(*values))

    private fun capturingTap(channelCount: Int, encoding: Int = C.ENCODING_PCM_16BIT) =
        PlayerAudioTap().apply {
            flush(PlayerAudioTap.OUTPUT_SAMPLE_RATE, channelCount, encoding)
            startCapturing()
        }

    @Test
    fun `stereo audio passes through unchanged`() {
        val tap = capturingTap(channelCount = 2)
        tap.handleBuffer(bufferOf(1, 2, 3, 4))

        val destination = ByteArray(4)
        assertEquals(4, tap.read(destination, 0, 4))
        assertContentEquals(bytesOf(1, 2, 3, 4), destination)
    }

    @Test
    fun `mono audio is duplicated into both channels`() {
        // Without this a mono file would stream at half the expected byte rate, and the far
        // end — configured for stereo — would play it at double speed.
        val tap = capturingTap(channelCount = 1)
        tap.handleBuffer(bufferOf(1, 2, 3, 4))

        val destination = ByteArray(8)
        assertEquals(8, tap.read(destination, 0, 8))
        assertContentEquals(bytesOf(1, 2, 1, 2, 3, 4, 3, 4), destination)
    }

    @Test
    fun `multichannel audio keeps the front pair`() {
        val tap = capturingTap(channelCount = 6)
        // Two 5.1 frames of six 16-bit samples each; only the first two samples survive.
        tap.handleBuffer(
            bufferOf(
                1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12,
                21, 22, 23, 24, 25, 26, 27, 28, 29, 30, 31, 32,
            ),
        )

        val destination = ByteArray(8)
        assertEquals(8, tap.read(destination, 0, 8))
        assertContentEquals(bytesOf(1, 2, 3, 4, 21, 22, 23, 24), destination)
    }

    @Test
    fun `captures nothing until capturing starts`() {
        // A host with no listeners must not be paying battery and data to fill a buffer.
        val tap = PlayerAudioTap()
        tap.flush(PlayerAudioTap.OUTPUT_SAMPLE_RATE, 2, C.ENCODING_PCM_16BIT)

        tap.handleBuffer(bufferOf(1, 2, 3, 4))

        val destination = ByteArray(4) { 9 }
        assertEquals(0, tap.read(destination, 0, 4))
        assertContentEquals(bytesOf(0, 0, 0, 0), destination)
    }

    @Test
    fun `stopping capture discards what was queued`() {
        val tap = capturingTap(channelCount = 2)
        tap.handleBuffer(bufferOf(1, 2, 3, 4))
        tap.stopCapturing()

        assertEquals(0, tap.read(ByteArray(4), 0, 4))
    }

    @Test
    fun `starting capture drops audio buffered beforehand`() {
        // A listener joining now should hear where the host is, not trail behind by whatever
        // was sitting in the buffer.
        val tap = capturingTap(channelCount = 2)
        tap.handleBuffer(bufferOf(1, 2, 3, 4))

        tap.startCapturing()

        assertEquals(0, tap.read(ByteArray(4), 0, 4))
    }

    @Test
    fun `a non 16-bit format is refused rather than reinterpreted`() {
        // Shipping float samples as though they were 16-bit integers is loud static on the
        // listener's end, so the tap stays quiet instead.
        val tap = PlayerAudioTap()
        tap.flush(PlayerAudioTap.OUTPUT_SAMPLE_RATE, 2, C.ENCODING_PCM_FLOAT)
        tap.startCapturing()

        tap.handleBuffer(bufferOf(1, 2, 3, 4))

        assertEquals(0, tap.read(ByteArray(4), 0, 4))
    }

    @Test
    fun `a format change clears audio from the previous track`() {
        val tap = capturingTap(channelCount = 2)
        tap.handleBuffer(bufferOf(1, 2, 3, 4))

        tap.flush(PlayerAudioTap.OUTPUT_SAMPLE_RATE, 1, C.ENCODING_PCM_16BIT)

        assertEquals(0, tap.read(ByteArray(4), 0, 4))
    }

    @Test
    fun `reports the sample rate it is being fed`() {
        // Expected to be 48 kHz — the Sonic processor ahead of the tap resamples to it. A
        // different value means the pipeline was rearranged and the stream would play back at
        // the wrong pitch.
        val tap = PlayerAudioTap()
        tap.flush(44_100, 2, C.ENCODING_PCM_16BIT)

        assertEquals(44_100, tap.inputSampleRate)
    }
}
