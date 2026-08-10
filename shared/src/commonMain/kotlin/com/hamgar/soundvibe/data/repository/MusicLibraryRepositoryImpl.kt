package com.hamgar.soundvibe.data.repository

import com.hamgar.soundvibe.data.mediasource.MediaFileDeleter
import com.hamgar.soundvibe.data.mediasource.MediaFileScanner
import com.hamgar.soundvibe.data.mediasource.MediaMetadataWriter
import com.hamgar.soundvibe.domain.model.MetadataWriteResult
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.repository.MusicLibraryRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class MusicLibraryRepositoryImpl(
    private val scanner: MediaFileScanner,
    private val deleter: MediaFileDeleter,
    private val metadataWriter: MediaMetadataWriter,
) : MusicLibraryRepository {

    private val _songs = MutableStateFlow<List<Song>>(emptyList())
    override val songs: StateFlow<List<Song>> = _songs.asStateFlow()

    override suspend fun scan() {
        _songs.value = scanner.scan().sortedBy { it.title.lowercase() }
    }

    override suspend fun delete(song: Song): Boolean = delete(listOf(song)).isNotEmpty()

    override suspend fun delete(songs: List<Song>): List<Song> {
        val removed = deleter.delete(songs)
        if (removed.isEmpty()) return emptyList()

        // Dropped from the list directly rather than by rescanning: a full scan is a
        // MediaStore query over the whole device, and the only things that changed are rows we
        // already know. Every screen reads this flow, so they all update together.
        //
        // Only what the deleter confirmed, never the requested set — below Android 11 a batch
        // can partially fail, and dropping a file that is still on the device would hide it
        // from the library until the next rescan.
        val removedIds = removed.mapTo(mutableSetOf()) { it.id }
        _songs.update { current -> current.filterNot { it.id in removedIds } }
        return removed
    }

    override suspend fun updateMetadata(
        song: Song,
        title: String,
        artist: String,
        album: String,
    ): MetadataWriteResult {
        val result = metadataWriter.write(song, title, artist, album)
        if (result !is MetadataWriteResult.Success) return result

        // Patched in place for the same reason a delete is: the platform has already accepted
        // the new values, and a full rescan to learn three fields we just wrote would be a
        // MediaStore query over the whole device. Every screen reads this flow, so the title
        // updates in the player, the library and the queue together.
        _songs.update { current ->
            current.map { if (it.id == song.id) result.song else it }
        }
        return result
    }
}
