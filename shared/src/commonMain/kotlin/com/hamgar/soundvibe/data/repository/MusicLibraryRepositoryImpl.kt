package com.hamgar.soundvibe.data.repository

import com.hamgar.soundvibe.data.mediasource.MediaFileScanner
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.repository.MusicLibraryRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class MusicLibraryRepositoryImpl(
    private val scanner: MediaFileScanner,
) : MusicLibraryRepository {

    private val _songs = MutableStateFlow<List<Song>>(emptyList())
    override val songs: StateFlow<List<Song>> = _songs.asStateFlow()

    override suspend fun scan() {
        _songs.value = scanner.scan().sortedBy { it.title.lowercase() }
    }
}
