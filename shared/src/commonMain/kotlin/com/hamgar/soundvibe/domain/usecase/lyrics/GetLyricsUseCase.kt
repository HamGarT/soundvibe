package com.hamgar.soundvibe.domain.usecase.lyrics

import com.hamgar.soundvibe.domain.model.LyricLine
import com.hamgar.soundvibe.domain.model.Lyrics
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.repository.LyricsRepository
import kotlinx.coroutines.flow.Flow

class GetLyricsUseCase(private val repository: LyricsRepository) {
    suspend operator fun invoke(song: Song): Lyrics = repository.getLyrics(song)
}

class SaveLyricsUseCase(private val repository: LyricsRepository) {
    suspend operator fun invoke(song: Song, lines: List<LyricLine>) =
        repository.saveLyrics(song, lines)
}

/** The player's view of a song's lyrics, kept current as they are edited. */
class ObserveLyricsUseCase(private val repository: LyricsRepository) {
    operator fun invoke(songId: String): Flow<Lyrics> = repository.observeLyrics(songId)
}
