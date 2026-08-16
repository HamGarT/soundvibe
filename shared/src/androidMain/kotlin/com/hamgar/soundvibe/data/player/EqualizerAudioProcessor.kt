package com.hamgar.soundvibe.data.player

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import java.nio.ByteBuffer

/**
 * The Media3 end of [EqualizerEngine]: a stage in ExoPlayer's audio sink that runs the user's
 * curve over the decoded PCM on its way to the speaker.
 *
 * A processor in the sink rather than an `android.media.audiofx.Equalizer` on the session id.
 * The platform effect is less code, but it publishes its own band centres — usually five,
 * chosen by the device — so the six frequencies this app's screen is drawn around would have
 * had to be mapped onto whatever the hardware offered, differently on every phone. It is also
 * simply missing on some devices, and silently so.
 *
 * All the arithmetic lives in [EqualizerEngine], in `commonMain`, which is what makes this file
 * as short as it is — and what will let iOS run the same filters once its player can host them.
 */
internal class EqualizerAudioProcessor(private val engine: EqualizerEngine) : BaseAudioProcessor() {

    /** Reused across callbacks: this runs on the audio thread, where allocating invites a GC
     *  pause the user hears as a click. */
    private var scratch = ShortArray(0)

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        // 16-bit is what the pipeline has already converted to by this point (see the sink in
        // AudioPlayer.android.kt). Refusing anything else makes an unexpected format a loud
        // failure at configuration time rather than noise coming out of the speaker.
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        }
        engine.configure(inputAudioFormat.sampleRate, inputAudioFormat.channelCount)
        return inputAudioFormat
    }

    /**
     * Deliberately **not** overridden to follow whether the curve does anything.
     *
     * `AudioSink` reads `isActive` when it configures the chain, so a processor that switched
     * itself off would keep its old answer until the next track — and switching the equaliser
     * on mid-song, which is the whole point of the master switch, would appear to do nothing.
     * Staying active costs a buffer copy on a flat curve, which is a memcpy against the
     * decoding and resampling already happening either side of it.
     */
    override fun queueInput(inputBuffer: ByteBuffer) {
        val byteCount = inputBuffer.remaining()
        if (byteCount == 0) return

        val sampleCount = byteCount / 2
        if (scratch.size < sampleCount) scratch = ShortArray(sampleCount)

        inputBuffer.asShortBuffer().get(scratch, 0, sampleCount)
        // Returns immediately when the curve is flat or the equaliser is off, so the cost in
        // the state the app ships in is the copy above and nothing more.
        engine.process(scratch, sampleCount)

        val outputBuffer = replaceOutputBuffer(byteCount)
        for (index in 0 until sampleCount) {
            outputBuffer.putShort(scratch[index])
        }
        // The input is consumed whole; the sink asserts on a processor that leaves some behind.
        inputBuffer.position(inputBuffer.limit())
        outputBuffer.flip()
    }

    /** A seek, a format change or a stop. The filters remember the last two samples they saw,
     *  and after a jump those are no longer the ones that came before. */
    override fun onFlush() {
        engine.reset()
    }
}
