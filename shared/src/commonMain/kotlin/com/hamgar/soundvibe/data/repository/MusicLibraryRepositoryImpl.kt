package com.hamgar.soundvibe.data.repository

import com.hamgar.soundvibe.data.mediasource.MediaFileDeleter
import com.hamgar.soundvibe.data.mediasource.MediaFileScanner
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.repository.MusicLibraryRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class MusicLibraryRepositoryImpl(
    private val scanner: MediaFileScanner,
    private val deleter: MediaFileDeleter,
) : MusicLibraryRepository {

    private val _songs = MutableStateFlow<List<Song>>(emptyList())
    override val songs: StateFlow<List<Song>> = _songs.asStateFlow()

    override suspend fun scan() {
        _songs.value = scanner.scan().sortedBy { it.title.lowercase() }
    }

    override suspend fun delete(song: Song): Boolean {
        if (!deleter.delete(song)) return false
        // Dropped from the list directly rather than by rescanning: a full scan is a
        // MediaStore query over the whole device, and the only thing that changed is one
        // known row. Every screen reads this flow, so they all update together.
        _songs.update { current -> current.filterNot { it.id == song.id } }
        return true
    }
}
