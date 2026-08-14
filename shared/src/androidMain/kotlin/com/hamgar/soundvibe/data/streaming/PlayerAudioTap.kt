package com.hamgar.soundvibe.data.streaming

import androidx.media3.common.C
import androidx.media3.exoplayer.audio.TeeAudioProcessor
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Copies the decoded audio of the track the user is playing, so it can be broadcast to
 * friends who tune in.
 *
 * This is the source of the outgoing stream: the user's own downloaded file, decoded by the
 * same ExoPlayer that is feeding their speaker. Nothing is uploaded — the PCM is picked up
 * after the decoder and before the speaker, re-encoded as Opus by WebRTC, and sent live.
 *
 * Taking it from inside our own player is what makes the audio clean. There is no microphone
 * anywhere in this path: no room noise, and no echo cancellation, noise suppression or
 * automatic gain control mangling music they were tuned for speech. It also sidesteps asking
 * for `RECORD_AUDIO`, a permission that reads as spying in a music app.
 *
 * Installed as the sink of a [TeeAudioProcessor], which passes audio through to the speaker
 * untouched and hands us a read-only copy — so a fault here cannot break the user's own
 * playback.
 *
 * Capture is **off** until [startCapturing]. A host publishing to nobody would burn battery
 * and mobile data for an audience that does not exist, so the stream only starts once
 * somebody actually tunes in.
 */
class PlayerAudioTap(bufferedMillis: Int = DEFAULT_BUFFERED_MILLIS) : TeeAudioProcessor.AudioBufferSink {

    private val ring = PcmRingBuffer(
        capacityBytes = OUTPUT_SAMPLE_RATE / 1000 * bufferedMillis * STEREO_FRAME_BYTES,
    )

    private val capturing = AtomicBoolean(false)

    /** Scratch buffers, reused: this runs on the audio thread, where per-callback allocation invites GC pauses. */
    private var scratch = ByteArray(0)
    private var stereoScratch = ByteArray(0)

    @Volatile
    private var inputChannelCount = 0

    @Volatile
    private var formatSupported = false

    /**
     * Sample rate the tap is receiving, as reported by the pipeline.
     *
     * Expected to be [OUTPUT_SAMPLE_RATE]: a [androidx.media3.common.audio.SonicAudioProcessor]
     * placed ahead of the tap resamples to it, because music files are usually 44.1 kHz while
     * WebRTC runs at 48 kHz. Publishing at the wrong rate plays the track back at the wrong
     * pitch and speed, so this is worth asserting on rather than trusting.
     */
    @Volatile
    var inputSampleRate = 0
        private set

    val isCapturing: Boolean get() = capturing.get()

    /** How much audio is queued right now — what the encoder primes against before draining. */
    val bufferedBytes: Int get() = ring.available

    /** Real audio bytes discarded because the stream could not keep up. */
    val droppedBytes: Long get() = ring.droppedBytes

    /** Bytes of silence emitted because playback could not keep up. */
    val silenceBytes: Long get() = ring.silenceBytes

    /**
     * Starts copying audio out.
     *
     * Anything buffered from before is dropped: it belongs to a moment that has already
     * passed, and a listener joining now should hear where the host *is*, not trail behind by
     * however long the tap sat idle.
     */
    fun startCapturing() {
        ring.clear()
        capturing.set(true)
    }

    fun stopCapturing() {
        capturing.set(false)
        ring.clear()
    }

    /**
     * Fills [destination] with the next slice of captured audio, padding with silence if
     * playback is paused or has fallen behind.
     *
     * This is the end the audio device module reads from, on WebRTC's own 10 ms clock.
     *
     * @return how many of the bytes written were real audio rather than padding.
     */
    fun read(destination: ByteArray, offset: Int, length: Int): Int =
        ring.read(destination, offset, length)

    override fun flush(sampleRateHz: Int, channelCount: Int, encoding: Int) {
        inputSampleRate = sampleRateHz
        inputChannelCount = channelCount
        // Everything upstream of the tap converts to 16-bit PCM, so anything else means the
        // pipeline was rearranged. Capture stops rather than shipping bytes reinterpreted as
        // the wrong format, which would be loud static on the listener's end.
        formatSupported = encoding == C.ENCODING_PCM_16BIT && channelCount >= 1

        // A format change means a new track, or the same track reconfigured. Either way the
        // queued bytes are the previous format and cannot be handed to a decoder expecting
        // the new one.
        ring.clear()
    }

    override fun handleBuffer(buffer: ByteBuffer) {
        if (!capturing.get() || !formatSupported) return

        val remaining = buffer.remaining()
        if (remaining <= 0) return

        if (scratch.size < remaining) scratch = ByteArray(remaining)
        // The buffer handed over is Tee's own read-only copy, so draining it here leaves the
        // audio going to the speaker untouched.
        buffer.get(scratch, 0, remaining)

        when (val channels = inputChannelCount) {
            OUTPUT_CHANNELS -> ring.write(scratch, 0, remaining)
            1 -> writeMonoAsStereo(remaining)
            else -> writeFrontPairAsStereo(remaining, channels)
        }
    }

    /**
     * Duplicates each mono sample into both channels.
     *
     * The sample's two bytes are copied verbatim rather than decoded into a number, which
     * keeps this independent of byte order — the pipeline hands over native-endian PCM and
     * the far end expects the same.
     */
    private fun writeMonoAsStereo(byteCount: Int) {
        val frames = byteCount / BYTES_PER_SAMPLE
        val outputBytes = frames * STEREO_FRAME_BYTES
        if (stereoScratch.size < outputBytes) stereoScratch = ByteArray(outputBytes)

        var out = 0
        for (frame in 0 until frames) {
            val input = frame * BYTES_PER_SAMPLE
            val low = scratch[input]
            val high = scratch[input + 1]
            stereoScratch[out++] = low
            stereoScratch[out++] = high
            stereoScratch[out++] = low
            stereoScratch[out++] = high
        }
        ring.write(stereoScratch, 0, out)
    }

    /**
     * Keeps the front-left/front-right pair of a multichannel track and discards the rest.
     *
     * A true downmix would fold the centre and surround channels in at reduced gain; this
     * drops them, so a 5.1 track loses whatever sits only in those channels — usually
     * dialogue, rarely anything in music. Multichannel music files are vanishingly rare on a
     * phone, and the alternative is not streaming them at all.
     */
    private fun writeFrontPairAsStereo(byteCount: Int, channels: Int) {
        val frameBytes = channels * BYTES_PER_SAMPLE
        val frames = byteCount / frameBytes
        val outputBytes = frames * STEREO_FRAME_BYTES
        if (stereoScratch.size < outputBytes) stereoScratch = ByteArray(outputBytes)

        for (frame in 0 until frames) {
            val input = frame * frameBytes
            scratch.copyInto(
                destination = stereoScratch,
                destinationOffset = frame * STEREO_FRAME_BYTES,
                startIndex = input,
                endIndex = input + STEREO_FRAME_BYTES,
            )
        }
        ring.write(stereoScratch, 0, outputBytes)
    }

    companion object {
        /** WebRTC's native rate. Anything else has to be resampled before it reaches the tap. */
        const val OUTPUT_SAMPLE_RATE = 48_000

        const val OUTPUT_CHANNELS = 2

        /** 16-bit PCM. */
        const val BYTES_PER_SAMPLE = 2

        const val STEREO_FRAME_BYTES = OUTPUT_CHANNELS * BYTES_PER_SAMPLE

        /**
         * How much audio the buffer holds.
         *
         * It only has to cover the jitter between ExoPlayer's decode bursts and WebRTC's
         * steady 10 ms pull — the network's own jitter buffer is on the listener's side, not
         * here. Larger would mostly add delay between what the host hears and what a friend
         * hears; smaller starts dropping audio on ordinary scheduling hiccups.
         */
        const val DEFAULT_BUFFERED_MILLIS = 200
    }
}
