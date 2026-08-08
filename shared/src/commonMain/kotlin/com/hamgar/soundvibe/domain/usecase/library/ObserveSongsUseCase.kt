package com.hamgar.soundvibe.domain.usecase.library

import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.repository.MusicLibraryRepository
import kotlinx.coroutines.flow.StateFlow

class ObserveSongsUseCase(private val repository: MusicLibraryRepository) {
    operator fun invoke(): StateFlow<List<Song>> = repository.songs
}
