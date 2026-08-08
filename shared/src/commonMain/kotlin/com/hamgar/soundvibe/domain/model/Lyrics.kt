package com.hamgar.soundvibe.domain.model

data class LyricLine(
    val timestampMs: Long,
    val text: String,
)

/** Empty when no `.lrc` sidecar file sits next to the song. */
data class Lyrics(
    val songId: String,
    val lines: List<LyricLine>,
) {
    companion object {
        fun empty(songId: String) = Lyrics(songId, emptyList())
    }
}
