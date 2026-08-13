package com.hamgar.soundvibe.data.streaming

import android.media.MediaCodec
import android.media.MediaCodecList
import android.media.MediaFormat
import com.hamgar.soundvibe.core.common.logDebug
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Encodes the audio coming off [PlayerAudioTap] as Opus, ready to be relayed into a LiveKit
 * room.
 *
 * Encoding on the phone rather than on the server is what keeps the pipeline free of
 * transcoding end to end: the frames produced here are forwarded verbatim by `signaling` and
 * again by the SFU, so nothing between this encoder and the listener's decoder ever re-codes
 * the audio. It also cuts the phone's uplink from ~1.5 Mbit/s of raw PCM to [DEFAULT_BITRATE],
 * which is the difference between usable and unusable on mobile data.
 *
 * Settings follow the project's audio decisions rather than the codec's voice-tuned defaults:
 * 48 kHz stereo at 128 kbps. There is no echo cancellation, noise suppression or gain control
 * anywhere in this path — those exist to make speech intelligible and they audibly wreck
 * music.
 *
 * `MediaCodec` gained an Opus *encoder* in Android 10, which is why the project's `minSdk` is
 * 29: the alternative was bundling libopus through the NDK for the sake of Android 7-9.
 */
class OpusStreamEncoder(
    private val tap: PlayerAudioTap,
    private val bitrate: Int = DEFAULT_BITRATE,
    private val onFrame: (frame: ByteArray, presentationTimeUs: Long) -> Unit,
) {

    private val running = AtomicBoolean(false)
    private var codec: MediaCodec? = null
    private var worker: Thread? = null

    val isRunning: Boolean get() = running.get()

    /** Why the encoder refused to start, for the UI to show. Null until one fails. */
    var failure: String? = null
        private set

    /**
     * Starts encoding, and tells the tap to begin capturing.
     *
     * Safe to call when already running, in which case it does nothing — a second listener
     * tuning in must not restart the stream underneath the first.
     */
    /**
     * @return false when the encoder could not be configured, leaving nothing started. The
     *   caller turns that into a message on screen — an exception thrown out of here would
     *   cross a coroutine boundary and disappear, which is exactly how this failure hid the
     *   first time: the button sat on LIVE while the codec had refused the format.
     */
    fun start(): Boolean {
        if (!running.compareAndSet(false, true)) return true

        // Deliberately minimal. An earlier version also set KEY_PCM_ENCODING and
        // KEY_MAX_INPUT_SIZE; the Codec2 Opus encoder rejected the format outright
        // ("We have a failed config" from media.swcodec) and configure() failed. Input
        // encoding is implied for an audio encoder, and the codec sizes its own buffers.
        val format = MediaFormat.createAudioFormat(
            MediaFormat.MIMETYPE_AUDIO_OPUS,
            PlayerAudioTap.OUTPUT_SAMPLE_RATE,
            PlayerAudioTap.OUTPUT_CHANNELS,
        ).apply {
            setInteger(MediaFormat.KEY_BIT_RATE, bitrate)
        }

        val encoder = try {
            MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_OPUS).also {
                it.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                it.start()
                logDebug(LOG, "encoder ready: ${it.name} @ ${bitrate / 1000} kbps")
            }
        } catch (t: Throwable) {
            logDebug(LOG, "encoder failed: ${t::class.simpleName}: ${t.message}")
            failure = "${t::class.simpleName}: ${t.message}"
            running.set(false)
            return false
        }
        codec = encoder

        tap.startCapturing()

        worker = Thread({ encodeLoop(encoder) }, "soundvibe-opus-encoder").apply {
            // Audio work that misses its deadline is heard as a gap, so it outranks the UI
            // work competing for the same cores.
            priority = Thread.MAX_PRIORITY
            start()
        }
        return true
    }

    /**
     * Stops encoding and releases the codec.
     *
     * The tap is stopped too: with nobody listening there is no reason to keep copying audio
     * out of the player, and that is what keeps a host who is merely listening alone from
     * paying for a broadcast nobody asked for.
     */
    fun stop() {
        if (!running.compareAndSet(true, false)) return

        worker?.join(STOP_TIMEOUT_MS)
        worker = null

        tap.stopCapturing()

        codec?.runCatching {
            stop()
            release()
        }
        codec = null
    }

    /**
     * Pulls one frame's worth of audio per slot, encodes it, and hands the result on.
     *
     * The loop is paced against the wall clock rather than against the tap, because the tap
     * never blocks — it pads with silence when playback is paused or stalls. Draining it as
     * fast as possible would produce hours of encoded silence in seconds; pacing keeps the
     * stream in step with real time, which is what "live" means here.
     */
    private fun encodeLoop(encoder: MediaCodec) {
        val pcm = ByteArray(FRAME_BYTES)
        val bufferInfo = MediaCodec.BufferInfo()
        val startNs = System.nanoTime()

        var framesRead = 0L
        var presentationTimeUs = 0L

        while (running.get()) {
            val dueNs = startNs + framesRead * FRAME_DURATION_US * NANOS_PER_MICRO
            val waitNs = dueNs - System.nanoTime()
            if (waitNs > 0) {
                try {
                    Thread.sleep(waitNs / NANOS_PER_MILLI, (waitNs % NANOS_PER_MILLI).toInt())
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                    break
                }
            }

            tap.read(pcm, 0, FRAME_BYTES)
            framesRead++

            val inputIndex = encoder.dequeueInputBuffer(DEQUEUE_TIMEOUT_US)
            if (inputIndex >= 0) {
                encoder.getInputBuffer(inputIndex)?.apply {
                    clear()
                    put(pcm)
                }
                encoder.queueInputBuffer(inputIndex, 0, FRAME_BYTES, presentationTimeUs, 0)
                presentationTimeUs += FRAME_DURATION_US
            }

            drain(encoder, bufferInfo)
        }
    }

    private fun drain(encoder: MediaCodec, bufferInfo: MediaCodec.BufferInfo) {
        while (true) {
            val outputIndex = encoder.dequeueOutputBuffer(bufferInfo, 0)
            if (outputIndex < 0) return

            val isCodecConfig = bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0
            if (!isCodecConfig && bufferInfo.size > 0) {
                val frame = ByteArray(bufferInfo.size)
                encoder.getOutputBuffer(outputIndex)?.apply {
                    position(bufferInfo.offset)
                    get(frame)
                }
                onFrame(frame, bufferInfo.presentationTimeUs)
            }
            // Codec-config output is the Opus identification header, not audio. Forwarding it
            // as a frame would put a burst of noise at the head of every stream.

            encoder.releaseOutputBuffer(outputIndex, false)
        }
    }

    companion object {
        private const val LOG = "[soundvibe-broadcast]"

        /** Matches `AudioPresets.MUSIC_HIGH_QUALITY_STEREO` on the LiveKit side. */
        const val DEFAULT_BITRATE = 128_000

        /**
         * Opus works in 20 ms frames by default, and WebRTC's packetisation assumes it.
         * Anything else would have to be repacketised somewhere downstream.
         */
        const val FRAME_DURATION_US = 20_000L

        /** 20 ms of 48 kHz 16-bit stereo. */
        const val FRAME_BYTES =
            (PlayerAudioTap.OUTPUT_SAMPLE_RATE / 1000) * 20 * PlayerAudioTap.STEREO_FRAME_BYTES

        private const val DEQUEUE_TIMEOUT_US = 0L
        private const val STOP_TIMEOUT_MS = 1_000L
        private const val NANOS_PER_MICRO = 1_000L
        private const val NANOS_PER_MILLI = 1_000_000L

        /**
         * Whether this device can encode Opus at all.
         *
         * `minSdk` guarantees the API level, but not the codec: this asks the device what it
         * actually has, because a missing encoder should disable broadcasting rather than
         * crash at the moment a friend tunes in.
         */
        fun isSupported(): Boolean {
            return MediaCodecList(MediaCodecList.REGULAR_CODECS)
                .codecInfos
                .any { info ->
                    info.isEncoder && info.supportedTypes.any { type ->
                        type.equals(MediaFormat.MIMETYPE_AUDIO_OPUS, ignoreCase = true)
                    }
                }
        }
    }
}
