package com.hamgar.soundvibe.domain.model

/**
 * The six bands the equaliser exposes, low to high.
 *
 * Six rather than the ten a desktop equaliser draws: on a phone the sliders have to stay wide
 * enough to grab with a thumb, and ten across a 360dp screen leaves each one narrower than the
 * finger meant to move it. The centres are spaced roughly a step and a half apart, which is
 * enough to shape a track without the neighbouring bands fighting each other.
 *
 * [label] is what the design prints under each slider — the frequency written the short way,
 * not the number in hertz.
 */
enum class EqBand(val hz: Int, val label: String) {
    HZ60(60, "60"),
    HZ150(150, "150"),
    HZ400(400, "400"),
    KHZ1(1_000, "1K"),
    KHZ2_4(2_400, "2.4K"),
    KHZ6(6_000, "6K"),
}

/**
 * The named curves offered as chips above the sliders.
 *
 * [gains] is one value per [EqBand], in the same order, in whole decibels. There is
 * deliberately no `CUSTOM` constant: "custom" is not a curve anybody can pick, it is what you
 * are left with after moving a slider, and it is represented by
 * [EqualizerSettings.preset] being null. A constant here would have to carry a `gains` list
 * that means nothing.
 */
enum class EqPreset(val label: String, val gains: List<Int>) {
    FLAT("FLAT", listOf(0, 0, 0, 0, 0, 0)),
    ROCK("ROCK", listOf(5, 3, -2, -1, 3, 5)),
    JAZZ("JAZZ", listOf(4, 2, -1, 1, 2, 3)),
    POP("POP", listOf(-1, 2, 4, 3, 0, -1)),
    BASS("BASS", listOf(8, 6, 2, 0, 0, 0)),
    VOCAL("VOCAL", listOf(-3, -1, 3, 5, 3, 0)),
}

/**
 * Everything the equaliser screen owns, stored as part of [AppSettings].
 *
 * [enabled] is kept apart from the curve on purpose. Switching the equaliser off has to leave
 * the sliders exactly where they were, so a user can compare the processed and unprocessed
 * track without losing the shape they just spent a minute dialling in — a switch that reset
 * the bands would make that comparison impossible.
 *
 * [preset] is null once the curve stops matching any named one, and comes *back* on its own
 * when a hand-moved slider lands on a preset's curve again — see [withGain]. That is why the
 * preset is derived from the gains rather than the gains from the preset: the sliders are the
 * value, the chip is a label for it.
 *
 * **Applied on Android, stored only on iOS.** `PlaybackRepositoryImpl` pushes this into
 * [AudioPlayer][com.hamgar.soundvibe.data.player.AudioPlayer], where the Android actual runs
 * it through [EqualizerEngine][com.hamgar.soundvibe.data.player.EqualizerEngine] in ExoPlayer's
 * audio sink. The iOS actual accepts it and does nothing, because `AVPlayer` has no filter
 * stage to hang it on — the filters themselves are `commonMain` and will carry over when that
 * player moves to `AVAudioEngine`.
 */
data class EqualizerSettings(
    val enabled: Boolean = false,
    val preset: EqPreset? = EqPreset.FLAT,
    val gains: List<Int> = EqPreset.FLAT.gains,
    /** Overall level before the bands, in decibels. See [PREAMP_RANGE]. */
    val preampDb: Int = 0,
    val bassBoost: Boolean = false,
    val spatialAudio: Boolean = false,
) {
    fun gainAt(band: EqBand): Int = gains.getOrElse(band.ordinal) { 0 }

    /** Moves one band, clamped, and re-derives [preset] from the curve that results. */
    fun withGain(band: EqBand, db: Int): EqualizerSettings {
        val next = gains.toMutableList().also {
            it[band.ordinal] = db.coerceIn(GAIN_RANGE.first, GAIN_RANGE.last)
        }
        return copy(gains = next, preset = presetMatching(next))
    }

    fun withPreset(preset: EqPreset): EqualizerSettings =
        copy(preset = preset, gains = preset.gains)

    fun withPreamp(db: Int): EqualizerSettings =
        copy(preampDb = db.coerceIn(PREAMP_RANGE.first, PREAMP_RANGE.last))

    /**
     * Back to flat: every band at zero, no preamp, both effects off.
     *
     * [enabled] survives, for the same reason it is a separate field — "reset" is about the
     * curve, and switching the equaliser off as a side effect of levelling it would be a
     * second, unasked-for change.
     */
    fun reset(): EqualizerSettings = EqualizerSettings(enabled = enabled)

    companion object {
        val GAIN_RANGE = -12..12
        val PREAMP_RANGE = -12..12

        /** The preset whose curve is exactly [gains], or null when it matches none. */
        fun presetMatching(gains: List<Int>): EqPreset? =
            EqPreset.entries.firstOrNull { it.gains == gains }

        /**
         * Forces a stored list into a usable curve: exactly one value per band, each in range.
         *
         * The stored form is text in a local file, so a list of the wrong length is reachable
         * — by a hand-edited row, or by a build that shipped a different set of bands. Padding
         * with zeroes keeps the sliders drawable either way, where trusting the list would
         * throw the first time the screen was opened.
         */
        fun normalizeGains(gains: List<Int>): List<Int> = List(EqBand.entries.size) { index ->
            gains.getOrElse(index) { 0 }.coerceIn(GAIN_RANGE.first, GAIN_RANGE.last)
        }
    }
}
