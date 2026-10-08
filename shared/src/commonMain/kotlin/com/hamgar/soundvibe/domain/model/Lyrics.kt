package com.hamgar.soundvibe.domain.model

data class LyricLine(
    val timestampMs: Long,
    val text: String,
) {
    /**
     * False for a line that has never been stamped.
     *
     * Worth checking rather than comparing against the position directly: [NO_TIMESTAMP] is
     * negative, so an untimed line is "before" every playback position and will win any
     * naive search for the current line.
     */
    val isTimed: Boolean get() = timestampMs != NO_TIMESTAMP

    companion object {
        /**
         * A line with no timing yet.
         *
         * `-1` rather than `0`, because zero is a legitimate stamp — plenty of tracks have a
         * line right at the start.
         */
        const val NO_TIMESTAMP = -1L
    }
}

/** Empty when no `.lrc` sidecar file sits next to the song. */
data class Lyrics(
    val songId: String,
    val lines: List<LyricLine>,
    /**
     * Which catalogue supplied these lines — a [LyricsSource] id, or null for lyrics the user
     * entered themselves (or fetched before origins were recorded).
     *
     * Carried on the document rather than looked up when needed: it is a property of what the
     * words *are* — the label at the top of the Lyrics tab — and a document without a recorded
     * origin does not become somebody's because a service was consulted later.
     */
    val source: String? = null,
) {
    companion object {
        fun empty(songId: String) = Lyrics(songId, emptyList())
    }
}
