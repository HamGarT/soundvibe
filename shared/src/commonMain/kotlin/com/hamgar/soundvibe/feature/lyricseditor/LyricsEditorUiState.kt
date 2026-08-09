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
}
