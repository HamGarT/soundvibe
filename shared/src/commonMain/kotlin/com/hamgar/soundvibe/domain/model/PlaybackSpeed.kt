package com.hamgar.soundvibe.domain.model

/**
 * How fast the track is played, as the steps the utility row cycles through.
 *
 * An enum rather than a free float because the control in the design is a single tap target
 * with a value beside it — it can only step, and a step needs a next one. It also keeps the
 * label and the multiplier together: "1.0x" has to be written exactly once, or the row and the
 * engine will eventually disagree about what is playing.
 *
 * Pitch is *not* corrected, on either platform. Both engines shift it by default when they
 * resample, and correcting it means a time-stretch that smears transients — on music, which
 * this app only plays, the artefacts are worse than the pitch change they avoid. (Media3 could
 * do it; `AVPlayer` would need a different algorithm setting per item. Neither is worth it
 * until somebody asks for spoken word.)
 */
enum class PlaybackSpeed(val label: String, val multiplier: Float) {
    HALF("0.5x", 0.5f),
    THREE_QUARTER("0.75x", 0.75f),
    NORMAL("1.0x", 1.0f),
    ONE_QUARTER("1.25x", 1.25f),
    ONE_HALF("1.5x", 1.5f),
    DOUBLE("2.0x", 2.0f);

    /** True for anything the user would notice — what the utility row lights the accent for. */
    val isModified: Boolean get() = this != NORMAL

    /** The next step, wrapping. The row has one tap and no menu, so wrapping is the only way
     *  back to a speed you have gone past. */
    fun next(): PlaybackSpeed = entries[(ordinal + 1) % entries.size]
}
