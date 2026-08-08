package com.hamgar.soundvibe.domain.usecase.lyrics

import com.hamgar.soundvibe.domain.model.Lyrics
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.repository.LyricsRepository

class GetLyricsUseCase(private val repository: LyricsRepository) {
    suspend operator fun invoke(song: Song): Lyrics = repository.getLyrics(song)
}
