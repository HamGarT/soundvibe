package com.hamgar.soundvibe.feature.nowplaying.lyrics

import com.hamgar.soundvibe.domain.model.LyricLine

data class LyricsUiState(
    val songId: String = "",
    val lines: List<LyricLine> = emptyList(),
    val activeLineIndex: Int = -1,
    /**
     * How far through the current track, 0..1.
     *
     * Only the placeholder uses it. Real lines carry their own timestamps and are matched
     * against the playback position directly; the placeholder bars have no timing of their
     * own, so they step through in proportion to the track instead — which is what keeps the
     * empty state looking like it belongs to the song playing rather than a frozen mock.
     */
    val progress: Float = 0f,
    /**
     * Which catalogue supplied the lines — a [com.hamgar.soundvibe.domain.model.LyricsSource]
     * id, or null for lyrics the user entered.
     *
     * Displayed as the small label under the header so a document's origin is visible where
     * the document is, not only recoverable from the database.
     */
    val source: String? = null,
)
