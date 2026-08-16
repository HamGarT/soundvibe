package com.hamgar.soundvibe.data.player

import com.hamgar.soundvibe.domain.model.EqBand
import com.hamgar.soundvibe.domain.model.EqPreset
import com.hamgar.soundvibe.domain.model.EqualizerSettings
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The filters, measured rather than inspected.
 *
 * Every test here plays a sine wave through the engine and compares its amplitude on the way
 * out with its amplitude on the way in — which is what a decibel *is*, and the only way to
 * tell a correct biquad from a plausible-looking one. Reading the coefficients back would only
 * prove they are the numbers this file's author expected.
 *
 * The measurements skip the first tenth of a second of every signal: a filter starts with no
 * history, and the first few milliseconds are its transient response settling rather than the
 * steady-state gain being asserted.
 */
class EqualizerEngineTest {

    @Test
    fun `a disabled equaliser leaves the samples untouched`() {
        val engine = engine(EqualizerSettings(enabled = false, gains = EqPreset.BASS.gains))
        val samples = sine(1_000.0)
        val original = samples.copyOf()

        engine.process(samples, samples.size)

        // Byte-identical, not "close enough": off has to mean the audio never went through a
        // filter at all, or the switch is a tone control with no neutral position.
        assertContentEquals(original, samples)
    }

    @Test
    fun `an enabled but flat equaliser leaves the samples untouched`() {
        val engine = engine(EqualizerSettings(enabled = true))
        val samples = sine(1_000.0)
        val original = samples.copyOf()

        engine.process(samples, samples.size)

        assertContentEquals(original, samples)
    }

    @Test
    fun `a band boosts its own centre frequency by the decibels asked for`() {
        EqBand.entries.forEach { band ->
            val engine = engine(
                EqualizerSettings(enabled = true).withGain(band, 6),
                // Half amplitude, so a 6 dB boost has somewhere to go without clipping —
                // which would flatten the peak and read as far less gain than was applied.
                )
            val samples = sine(band.hz.toDouble(), amplitude = 0.25)
            val before = peak(samples)

            engine.process(samples, samples.size)

            assertEquals(
                expected = 6.0,
                actual = decibels(peak(samples) / before),
                absoluteTolerance = 0.6,
                message = "${band.label} Hz should be lifted 6 dB",
            )
        }
    }

    @Test
    fun `a band cuts its own centre frequency`() {
        val engine = engine(EqualizerSettings(enabled = true).withGain(EqBand.KHZ1, -12))
        val samples = sine(1_000.0)
        val before = peak(samples)

        engine.process(samples, samples.size)

        assertEquals(-12.0, decibels(peak(samples) / before), absoluteTolerance = 0.6)
    }

    @Test
    fun `a band leaves distant frequencies alone`() {
        // The point of six separate sliders: lifting the bottom must not lift the top with it.
        val engine = engine(EqualizerSettings(enabled = true).withGain(EqBand.HZ60, 12))
        val samples = sine(6_000.0, amplitude = 0.25)
        val before = peak(samples)

        engine.process(samples, samples.size)

        assertTrue(
            abs(decibels(peak(samples) / before)) < 1.0,
            "6 kHz should be untouched by a 60 Hz boost",
        )
    }

    @Test
    fun `the preamp moves the whole signal`() {
        val engine = engine(EqualizerSettings(enabled = true).withPreamp(-6))
        val samples = sine(1_000.0)
        val before = peak(samples)

        engine.process(samples, samples.size)

        assertEquals(-6.0, decibels(peak(samples) / before), absoluteTolerance = 0.5)
    }

    @Test
    fun `bass boost lifts below its corner and not above it`() {
        val settings = EqualizerSettings(enabled = true, bassBoost = true)

        val low = sine(50.0, amplitude = 0.25)
        val lowBefore = peak(low)
        engine(settings).process(low, low.size)

        val high = sine(4_000.0, amplitude = 0.25)
        val highBefore = peak(high)
        engine(settings).process(high, high.size)

        // A shelf, so 50 Hz gets nearly the full lift — the corner is 120 Hz and this is well
        // below it — while 4 kHz is on the flat part of the curve.
        assertTrue(decibels(peak(low) / lowBefore) > 4.5, "50 Hz should be lifted")
        assertTrue(abs(decibels(peak(high) / highBefore)) < 1.0, "4 kHz should be untouched")
    }

    @Test
    fun `spatial audio widens the sides and leaves a centred signal alone`() {
        val settings = EqualizerSettings(enabled = true, spatialAudio = true)

        // Identical in both channels: nothing but mid, which widening must not touch, or
        // every vocal in the library would change level when the switch is thrown.
        val centred = sine(1_000.0, amplitude = 0.25)
        val original = centred.copyOf()
        engine(settings).process(centred, centred.size)
        assertContentEquals(original, centred)

        // Opposite in both channels: nothing but side, which is what gets scaled up.
        val sides = sine(1_000.0, amplitude = 0.25, invertRight = true)
        val before = peak(sides)
        engine(settings).process(sides, sides.size)
        assertTrue(peak(sides) > before * 1.4, "a side-only signal should be widened")
    }

    @Test
    fun `clipping is hard rather than wrapping around`() {
        // A boost on an already-loud track reaches the rails; what must not happen is the
        // wrap-around a plain Short cast gives, where a peak that goes over full scale comes
        // back as a full-scale peak of the opposite sign — heard as a violent crackle.
        val engine = engine(EqualizerSettings(enabled = true).withPreamp(12))
        val samples = sine(1_000.0, amplitude = 0.9)

        engine.process(samples, samples.size)

        val original = sine(1_000.0, amplitude = 0.9)
        samples.forEachIndexed { index, sample ->
            if (original[index] > 0) {
                assertTrue(sample > 0, "a positive sample must not wrap to negative")
            } else if (original[index] < 0) {
                assertTrue(sample < 0, "a negative sample must not wrap to positive")
            }
        }
    }

    @Test
    fun `a reconfigured engine keeps its curve`() {
        // Bluetooth headphones connecting mid-track re-runs configure() with a new sample
        // rate. The curve is the user's, not the stream's, and must survive that.
        val engine = EqualizerEngine().apply {
            configure(SAMPLE_RATE, CHANNELS)
            update(EqualizerSettings(enabled = true).withGain(EqBand.KHZ1, 6))
            configure(sampleRateHz = 44_100, channelCount = CHANNELS)
        }
        val samples = sine(1_000.0, amplitude = 0.25, sampleRateHz = 44_100)
        val before = peak(samples)

        engine.process(samples, samples.size)

        assertEquals(6.0, decibels(peak(samples) / before), absoluteTolerance = 0.6)
    }

    /* ── Ayudantes ────────────────────────────────────────────────────────── */

    private fun engine(settings: EqualizerSettings) = EqualizerEngine().apply {
        configure(SAMPLE_RATE, CHANNELS)
        update(settings)
    }

    /** A second of interleaved stereo sine, as 16-bit samples. */
    private fun sine(
        frequencyHz: Double,
        amplitude: Double = 0.5,
        invertRight: Boolean = false,
        sampleRateHz: Int = SAMPLE_RATE,
    ): ShortArray {
        val frames = sampleRateHz
        return ShortArray(frames * CHANNELS) { index ->
            val frame = index / CHANNELS
            val value = sin(2.0 * PI * frequencyHz * frame / sampleRateHz) *
                amplitude * Short.MAX_VALUE
            val signed = if (invertRight && index % CHANNELS == 1) -value else value
            signed.roundToInt().toShort()
        }
    }

    /** The loudest sample in the settled part of the signal — see the note on this class. */
    private fun peak(samples: ShortArray): Double {
        val skip = samples.size / 10
        var peak = 0.0
        for (index in skip until samples.size) {
            val magnitude = abs(samples[index].toDouble())
            if (magnitude > peak) peak = magnitude
        }
        return peak
    }

    private fun decibels(ratio: Double): Double = 20.0 * log10(ratio)

    private companion object {
        const val SAMPLE_RATE = 48_000
        const val CHANNELS = 2
    }
}
