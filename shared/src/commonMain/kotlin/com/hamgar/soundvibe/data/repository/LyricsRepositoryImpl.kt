package com.hamgar.soundvibe.data.repository

import com.hamgar.soundvibe.domain.model.Lyrics
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.repository.LyricsRepository

/** No `.lrc` sidecar reading yet — always reports [Lyrics.empty]. Reading and parsing
 *  the sidecar file next to [Song.uri] is platform-specific (needs an `expect` file
 *  reader); see the `data/metadata` seam sketched in docs/ARCHITECTURE.md. */
class LyricsRepositoryImpl : LyricsRepository {
    override suspend fun getLyrics(song: Song): Lyrics = Lyrics.empty(song.id)
}
