package com.hamgar.soundvibe.domain.usecase.library

import com.hamgar.soundvibe.domain.repository.MusicLibraryRepository

class ScanLibraryUseCase(private val repository: MusicLibraryRepository) {
    suspend operator fun invoke() = repository.scan()
}
