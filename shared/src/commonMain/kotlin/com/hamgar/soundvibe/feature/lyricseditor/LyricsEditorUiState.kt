package com.hamgar.soundvibe.feature.lyricseditor

import com.hamgar.soundvibe.domain.model.LyricLine

/** Which half of the editor is showing — the design's Simple / Synced toggle. */
enum class LyricsEditorMode { SIMPLE, SYNCED }

/** Re-exported so the editor's own files need only one lyrics import. */
const val NO_TIMESTAMP = LyricLine.NO_TIMESTAMP

data class LyricsEditorUiState(
    val songTitle: String = "",
    val mode: LyricsEditorMode = LyricsEditorMode.SIMPLE,
    val lines: List<LyricLine> = emptyList(),
    /** Live playback position, which is what the stamp buttons record. */
    val positionMs: Long = 0L,
    /** The track's length, for the scrub bar to measure the position against. */
    val durationMs: Long = 0L,
    val isPlaying: Boolean = false,
    /** True once the working copy matches what is stored, so the tick can go quiet. */
    val isSaved: Boolean = true,
) {
    val hasSong: Boolean get() = songTitle.isNotEmpty()

    /** `ghost girl.lrc` — the sidecar this would be, named after the track. */
    val fileLabel: String get() = if (hasSong) "$songTitle.lrc" else "No track playing"

    val lineCountLabel: String get() = when (lines.size) {
        1 -> "1 LINE"
        else -> "${lines.size} LINES"
    }

    /** The first line still waiting for a timestamp — what "Stamp next line" acts on. */
    val nextUnstampedIndex: Int get() = lines.indexOfFirst { !it.isTimed }

    val nextUnstampedText: String
        get() = lines.getOrNull(nextUnstampedIndex)?.text ?: "All lines timed"

    /** How far through the track, 0..1. Zero rather than a guess when the length is unknown,
     *  which is what an idle player reports. */
    val progress: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f

    val hasLines: Boolean get() = lines.isNotEmpty()

    /** Whether there is any timing to throw away — what "clear timings" acts on. */
    val hasAnyTiming: Boolean get() = lines.any { it.isTimed }
}
