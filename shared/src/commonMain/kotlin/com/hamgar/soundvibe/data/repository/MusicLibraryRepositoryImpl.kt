package com.hamgar.soundvibe.data.repository

import com.hamgar.soundvibe.data.mediasource.MediaFileDeleter
import com.hamgar.soundvibe.data.mediasource.MediaFileScanner
import com.hamgar.soundvibe.data.mediasource.MediaMetadataWriter
import com.hamgar.soundvibe.domain.model.AlbumWriteResult
import com.hamgar.soundvibe.domain.model.MetadataWriteResult
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.repository.MusicLibraryRepository
import com.hamgar.soundvibe.domain.repository.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

class MusicLibraryRepositoryImpl(
    private val scanner: MediaFileScanner,
    private val deleter: MediaFileDeleter,
    private val metadataWriter: MediaMetadataWriter,
    settings: SettingsRepository,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) : MusicLibraryRepository {

    /** Everything the scan found, voice notes included. [songs] is the filtered view of it. */
    private val _songs = MutableStateFlow<List<Song>>(emptyList())
    private val includeVoiceNotes = settings.settings.map { it.includeVoiceNotes }.distinctUntilChanged()

    /**
     * The library as the user has asked to see it.
     *
     * Filtered here rather than during the scan so that turning the preference on or off is
     * immediate: the alternative re-reads every audio file on the device to answer a question
     * already answered for each one, and leaves the user staring at a spinner after flipping a
     * switch. See [Song.isVoiceNote].
     */
    override val songs: StateFlow<List<Song>> =
        combine(_songs, includeVoiceNotes) { all, include ->
            all.visibleSongs(include)
        }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    override suspend fun scan() {
        _songs.value = scanner.scan().sortedBy { it.title.lowercase() }
        combine(songs, _songs, includeVoiceNotes) { visible, all, include ->
            visible == all.visibleSongs(include)
        }.first { it }
    }

    private fun List<Song>.visibleSongs(includeVoiceNotes: Boolean): List<Song> =
        if (includeVoiceNotes) this else filterNot { it.isVoiceNote }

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
        cover: ByteArray?,
    ): MetadataWriteResult {
        val result = metadataWriter.write(song, title, artist, album, cover)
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

    override suspend fun updateAlbumMetadata(
        songs: List<Song>,
        album: String?,
        cover: ByteArray?,
    ): AlbumWriteResult {
        val result = metadataWriter.writeAlbumInfo(songs, album, cover)

        // Patched from whatever came back written, never from what was asked for: a partial
        // result means some of these files are still carrying their old tags, and showing the
        // new album name on a track that kept the old one would be a lie the next rescan
        // would quietly correct.
        val written = when (result) {
            is AlbumWriteResult.Success -> result.songs
            is AlbumWriteResult.Partial -> result.songs
            else -> emptyList()
        }
        if (written.isNotEmpty()) {
            val byId = written.associateBy { it.id }
            _songs.update { current -> current.map { byId[it.id] ?: it } }
        }
        return result
    }
}
