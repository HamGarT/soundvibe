package com.hamgar.soundvibe.domain.usecase.library

import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.repository.MusicLibraryRepository

/** Returns false if the file is still on the device — on Android the user can decline. */
class DeleteSongUseCase(private val repository: MusicLibraryRepository) {
    suspend operator fun invoke(song: Song): Boolean = repository.delete(song)
}
