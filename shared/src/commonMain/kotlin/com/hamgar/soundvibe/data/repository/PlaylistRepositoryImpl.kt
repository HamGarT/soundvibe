package com.hamgar.soundvibe.data.repository

import com.hamgar.soundvibe.data.sample.SampleContent
import com.hamgar.soundvibe.domain.model.Playlist
import com.hamgar.soundvibe.domain.repository.PlaylistRepository
import kotlin.random.Random
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** In-memory only — edits and the seeded crates alike are gone on restart. Swap for a
 *  SQLDelight-backed impl once the local database lands (see docs/ARCHITECTURE.md).
 *  Pass `emptyList()` for [initial] to see the real no-playlists empty state. */
class PlaylistRepositoryImpl(initial: List<Playlist> = SampleContent.playlists) : PlaylistRepository {

    private val _playlists = MutableStateFlow(initial)
    override val playlists: StateFlow<List<Playlist>> = _playlists.asStateFlow()

    override suspend fun createPlaylist(name: String): Playlist {
        val playlist = Playlist(id = Random.nextLong().toString(), name = name)
        _playlists.update { it + playlist }
        return playlist
    }

    override suspend fun deletePlaylist(playlistId: String) {
        _playlists.update { list -> list.filterNot { it.id == playlistId } }
    }

    override suspend fun addSong(playlistId: String, songId: String) {
        _playlists.update { list -> list.map { it.withSongAdded(playlistId, songId) } }
    }

    override suspend fun removeSong(playlistId: String, songId: String) {
        _playlists.update { list -> list.map { it.withSongRemoved(playlistId, songId) } }
    }

    override suspend fun reorderSongs(playlistId: String, songIds: List<String>) {
        _playlists.update { list -> list.map { if (it.id == playlistId) it.copy(songIds = songIds) else it } }
    }

    private fun Playlist.withSongAdded(playlistId: String, songId: String) =
        if (id == playlistId) copy(songIds = songIds + songId) else this

    private fun Playlist.withSongRemoved(playlistId: String, songId: String) =
        if (id == playlistId) copy(songIds = songIds - songId) else this
}
