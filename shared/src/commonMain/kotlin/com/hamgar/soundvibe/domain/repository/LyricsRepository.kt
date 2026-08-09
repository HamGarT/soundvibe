package com.hamgar.soundvibe.domain.repository

import com.hamgar.soundvibe.domain.model.LyricLine
import com.hamgar.soundvibe.domain.model.Lyrics
import com.hamgar.soundvibe.domain.model.Song
import kotlinx.coroutines.flow.Flow

interface LyricsRepository {
    /**
     * The song's lyrics, or [Lyrics.empty] if it has none.
     *
     * Also **re-keys** a document whose song id has changed since it was written: if nothing
     * matches [Song.id], the store is searched by title, artist and duration, and any match is
     * moved onto the current id. That is what keeps lyrics attached across a file being
     * deleted and re-added, Media Storage being cleared, or — on iOS, where the id is the file
     * path — the file simply being moved.
     *
     * Suspending and mutating, which is why it is separate from [observeLyrics]: the repair
     * happens once when a track is opened, not on every emission.
     */
    suspend fun getLyrics(song: Song): Lyrics

    /**
     * The song's lyrics, re-emitted whenever they are written.
     *
     * The player needs this rather than [getLyrics]: a one-shot read only reflects the store
     * at the moment it ran, so saving an edit would not reach a Lyrics tab that had already
     * loaded.
     *
     * Keyed by id alone and does no repair — call [getLyrics] first if the id may be stale.
     *
     * The editor still uses [getLyrics], deliberately. It holds a working copy that the user
     * is part-way through changing, and a live stream would fight those edits.
     */
    fun observeLyrics(songId: String): Flow<Lyrics>

    /**
     * Replaces everything stored for [song], and records the fingerprint [getLyrics] uses to
     * find it again.
     *
     * Takes the [Song] rather than a [Lyrics] so the fingerprint is always written alongside —
     * a document saved without one is invisible to the fallback.
     */
    suspend fun saveLyrics(song: Song, lines: List<LyricLine>)
}
