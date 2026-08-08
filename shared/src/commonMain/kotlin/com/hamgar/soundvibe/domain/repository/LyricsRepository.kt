package com.hamgar.soundvibe.domain.repository

import com.hamgar.soundvibe.domain.model.Lyrics
import com.hamgar.soundvibe.domain.model.Song

interface LyricsRepository {
    /** Returns [Lyrics.empty] when no `.lrc` sidecar sits next to the song. */
    suspend fun getLyrics(song: Song): Lyrics
}
