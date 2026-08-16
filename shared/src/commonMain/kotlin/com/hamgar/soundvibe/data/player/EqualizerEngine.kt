package com.hamgar.soundvibe.data.player

import com.hamgar.soundvibe.domain.model.EqBand
import com.hamgar.soundvibe.domain.model.EqualizerSettings
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The equaliser itself: it takes decoded PCM and applies the user's curve to it.
 *
 * Plain `commonMain` Kotlin over a `ShortArray`, with no platform audio types anywhere in it,
 * for two reasons. The bands are then *exactly* the ones the screen draws — Android's
 * `android.media.audiofx.Equalizer` hands back whatever centres the hardware happens to
 * implement, usually five of them, and a slider labelled 2.4K that moves something else is
 * worse than no equaliser. And the same filters will drive iOS when its player moves off
 * `AVPlayer`, which cannot do this at all.
 *
 * Six [peaking][BiquadCoefficients.peaking] filters, one per [EqBand], plus a low shelf for
 * bass boost. Cascaded biquads: each one is second-order, and stacking them multiplies their
 * responses, which is how a handful of cheap filters becomes an arbitrary curve.
 *
 * **Not thread-safe, by design.** [process] runs on the audio thread and must not allocate or
 * lock; [update] is called from whatever collects settings. The hand-off between them is a
 * single volatile-ish reference swap — a curve applied one buffer late is inaudible, where a
 * lock on the audio thread is a dropout.
 */
class EqualizerEngine {

    private var sampleRateHz = 0
    private var channelCount = 0

    /**
     * The filter states, indexed `[channel][filter]`.
     *
     * State is *per channel* because a biquad remembers its last two input and output samples,
     * and left and right are different signals. Sharing one filter across both would feed each
     * channel the other's history — audible as a smeared, phasey centre image.
     */
    private var filters: Array<Array<Biquad>> = emptyArray()

    /** What [process] actually reads. Swapped wholesale by [update] rather than mutated. */
    private var curve: Curve = Curve.Bypass

    /**
     * True when the curve does anything at all.
     *
     * Read by the platform processor to skip the filter loop on a flat, disabled equaliser —
     * which is the state the app ships in, so it is the one worth costing nothing.
     */
    val isActive: Boolean get() = curve !== Curve.Bypass

    /**
     * Binds the engine to a stream format. Safe to call again when the format changes; the
     * filters are rebuilt, because their coefficients are derived from the sample rate.
     */
    fun configure(sampleRateHz: Int, channelCount: Int) {
        if (this.sampleRateHz == sampleRateHz && this.channelCount == channelCount) return
        this.sampleRateHz = sampleRateHz
        this.channelCount = channelCount
        filters = Array(channelCount) { Array(FILTER_COUNT) { Biquad() } }
        rebuild()
    }

    fun update(settings: EqualizerSettings) {
        pending = settings
        rebuild()
    }

    /** Drops the filter history — after a seek, so the samples either side are not filtered
     *  together as if they had been adjacent. */
    fun reset() {
        filters.forEach { channel -> channel.forEach(Biquad::reset) }
    }

    private var pending = EqualizerSettings()

    private fun rebuild() {
        val settings = pending
        if (sampleRateHz <= 0 || channelCount <= 0) return

        // "Enabled but flat" is genuinely nothing to do, and is worth detecting: it is where
        // the sliders sit until somebody moves one.
        val doesNothing = !settings.enabled ||
            (settings.gains.all { it == 0 } &&
                settings.preampDb == 0 &&
                !settings.bassBoost &&
                !settings.spatialAudio)

        curve = if (doesNothing) {
            Curve.Bypass
        } else {
            Curve(
                preampGain = 10.0.pow(settings.preampDb / 20.0),
                // Widening only means anything with a left and a right to widen. On mono the
                // side signal is zero and the maths would be a no-op anyway; skipping it says
                // so without spending the arithmetic on every sample.
                stereoWidth = if (settings.spatialAudio && channelCount == 2) SPATIAL_WIDTH else 1.0,
                // Only the bands actually doing something. A 0 dB bell is the identity filter,
                // so leaving it in the chain would spend six multiplies per sample to compute
                // the sample back — and, since the result is rounded to 16 bits at the end,
                // would round-trip the audio through arithmetic it never needed to touch.
                bands = EqBand.entries
                    .filter { settings.gainAt(it) != 0 }
                    .map { band ->
                        BiquadCoefficients.peaking(
                            sampleRateHz = sampleRateHz,
                            centreHz = band.hz.toDouble(),
                            q = BAND_Q,
                            gainDb = settings.gainAt(band).toDouble(),
                        )
                    },
                bassShelf = if (settings.bassBoost) {
                    BiquadCoefficients.lowShelf(
                        sampleRateHz = sampleRateHz,
                        cornerHz = BASS_BOOST_HZ,
                        gainDb = BASS_BOOST_DB,
                    )
                } else {
                    null
                },
            )
        }
        reset()
    }

    /**
     * Filters [count] interleaved 16-bit samples in place.
     *
     * In place and over a `ShortArray` because this is the audio thread: the buffer is handed
     * back to the platform within a couple of milliseconds, and an allocation here is a GC
     * pause the user hears as a click.
     */
    fun process(samples: ShortArray, count: Int) {
        val curve = this.curve
        if (curve === Curve.Bypass || channelCount <= 0) return

        val frames = count / channelCount
        var index = 0
        repeat(frames) {
            // Every channel of one frame, then the next frame: interleaved order, which is
            // also what the stereo stage below needs both channels present for.
            for (channel in 0 until channelCount) {
                var sample = samples[index + channel] * curve.preampGain

                val channelFilters = filters[channel]
                for (band in curve.bands.indices) {
                    sample = channelFilters[band].process(sample, curve.bands[band])
                }
                // The shelf takes the slot after the active bands — which moves as bands come
                // and go, but never past [FILTER_COUNT], and the states are reset whenever the
                // curve is rebuilt anyway.
                curve.bassShelf?.let { shelf ->
                    sample = channelFilters[curve.bands.size].process(sample, shelf)
                }

                samples[index + channel] = sample.toPcm()
            }

            if (curve.stereoWidth != 1.0) {
                widen(samples, index, curve.stereoWidth)
            }
            index += channelCount
        }
    }

    /**
     * Stereo widening, as mid/side.
     *
     * The mid (what both speakers share — usually the vocal and the bass) is left alone and
     * the side (what they differ by) is scaled up, which pushes the image outward without
     * moving anything that was centred. Turning up both channels would just be volume.
     */
    private fun widen(samples: ShortArray, index: Int, width: Double) {
        val left = samples[index].toDouble()
        val right = samples[index + 1].toDouble()
        val mid = (left + right) / 2.0
        val side = (left - right) / 2.0 * width
        samples[index] = (mid + side).toPcm()
        samples[index + 1] = (mid - side).toPcm()
    }

    /**
     * One stage's worth of state, `y = b0·x + b1·x₁ + b2·x₂ − a1·y₁ − a2·y₂`.
     *
     * The coefficients are *passed in* rather than held here, so a curve change is one
     * reference swap in [Curve] and never leaves a filter half-updated between samples.
     */
    private class Biquad {
        private var x1 = 0.0
        private var x2 = 0.0
        private var y1 = 0.0
        private var y2 = 0.0

        fun process(input: Double, c: BiquadCoefficients): Double {
            val output = c.b0 * input + c.b1 * x1 + c.b2 * x2 - c.a1 * y1 - c.a2 * y2
            x2 = x1
            x1 = input
            y2 = y1
            y1 = output
            return output
        }

        fun reset() {
            x1 = 0.0
            x2 = 0.0
            y1 = 0.0
            y2 = 0.0
        }
    }

    /** Everything [process] needs, as one immutable object so it can be swapped atomically. */
    private class Curve(
        val preampGain: Double,
        val stereoWidth: Double,
        val bands: List<BiquadCoefficients>,
        val bassShelf: BiquadCoefficients?,
    ) {
        companion object {
            /** The identity curve, compared by reference — see [isActive]. */
            val Bypass = Curve(1.0, 1.0, emptyList(), null)
        }
    }

    private companion object {
        /**
         * How wide each band's bell is.
         *
         * The centres are about 1.3 octaves apart, and a Q of 1 gives each bell roughly that
         * width at −3 dB: neighbouring sliders meet rather than overlapping into one another
         * (which makes two sliders behave like one) or leaving a dip between them (which makes
         * a boost audible as a whistle at its centre).
         */
        const val BAND_Q = 1.0

        /** The design's own words for the bass switch: "Lift below 120 Hz". */
        const val BASS_BOOST_HZ = 120.0
        const val BASS_BOOST_DB = 6.0

        /** 1.0 is untouched stereo, 2.0 is twice the difference between the channels. */
        const val SPATIAL_WIDTH = 1.6

        /** Every band, plus the bass shelf — the most stages one channel can ever need. */
        val FILTER_COUNT = EqBand.entries.size + 1
    }
}

/**
 * A second-order section's five coefficients, normalised so `a0` is 1 and drops out.
 *
 * Built with the standard "Audio EQ Cookbook" formulas — the bilinear transform of an analogue
 * filter, which is what makes a digital bell at 1 kHz sound like the analogue one it is
 * modelled on rather than like a resonance that happens to peak nearby.
 */
private class BiquadCoefficients(
    val b0: Double,
    val b1: Double,
    val b2: Double,
    val a1: Double,
    val a2: Double,
) {
    companion object {
        /** A bell at [centreHz]: boost or cut around it, with everything either side untouched. */
        fun peaking(
            sampleRateHz: Int,
            centreHz: Double,
            q: Double,
            gainDb: Double,
        ): BiquadCoefficients {
            val a = 10.0.pow(gainDb / 40.0)
            val w0 = 2.0 * PI * centreHz / sampleRateHz
            val cosW0 = cos(w0)
            val alpha = sin(w0) / (2.0 * q)

            return normalised(
                b0 = 1.0 + alpha * a,
                b1 = -2.0 * cosW0,
                b2 = 1.0 - alpha * a,
                a0 = 1.0 + alpha / a,
                a1 = -2.0 * cosW0,
                a2 = 1.0 - alpha / a,
            )
        }

        /**
         * A shelf: everything below [cornerHz] lifted by [gainDb], everything above it left
         * alone.
         *
         * A shelf rather than another bell because "lift below 120 Hz" means the whole bottom
         * end, down to the lowest note in the track. A bell at 120 Hz would boost 120 and let
         * a 40 Hz kick through untouched, which is the opposite of what a bass switch is for.
         */
        fun lowShelf(sampleRateHz: Int, cornerHz: Double, gainDb: Double): BiquadCoefficients {
            val a = 10.0.pow(gainDb / 40.0)
            val w0 = 2.0 * PI * cornerHz / sampleRateHz
            val cosW0 = cos(w0)
            // Shelf slope S = 1 — as steep as it goes without overshooting into a bump at the
            // corner, which on a bass control is heard as a boom on one note.
            val alpha = sin(w0) / 2.0 * sqrt(2.0)
            val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha

            return normalised(
                b0 = a * ((a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha),
                b1 = 2.0 * a * ((a - 1.0) - (a + 1.0) * cosW0),
                b2 = a * ((a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha),
                a0 = (a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha,
                a1 = -2.0 * ((a - 1.0) + (a + 1.0) * cosW0),
                a2 = (a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha,
            )
        }

        private fun normalised(
            b0: Double,
            b1: Double,
            b2: Double,
            a0: Double,
            a1: Double,
            a2: Double,
        ) = BiquadCoefficients(b0 / a0, b1 / a0, b2 / a0, a1 / a0, a2 / a0)
    }
}

/**
 * Back to a 16-bit sample, clipped at the rails.
 *
 * Boosting a track that was already mastered close to full scale *will* reach them — which is
 * exactly what the preamp is for, and why it is next to the sliders rather than buried in
 * Settings. Clipping hard is the honest failure: it sounds like the distortion it is, where a
 * limiter would quietly duck the loud parts and leave the user wondering why the curve stopped
 * doing anything.
 *
 * Rounded, not truncated. `toInt()` truncates toward zero, which on a signal centred at zero
 * biases every sample by up to a whole step *toward* zero — a half-step of quantisation noise
 * added to the whole track, for nothing, on every buffer that passes through a filter.
 */
private fun Double.toPcm(): Short =
    coerceIn(Short.MIN_VALUE.toDouble(), Short.MAX_VALUE.toDouble()).roundToInt().toShort()
