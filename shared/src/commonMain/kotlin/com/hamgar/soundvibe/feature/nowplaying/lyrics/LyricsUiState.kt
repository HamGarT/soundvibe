package com.hamgar.soundvibe.feature.nowplaying.lyrics

import com.hamgar.soundvibe.domain.model.LyricLine

data class LyricsUiState(
    val lines: List<LyricLine> = emptyList(),
    val activeLineIndex: Int = -1,
)
