package com.hamgar.soundvibe.domain.repository

import com.hamgar.soundvibe.domain.model.Playlist
import kotlinx.coroutines.flow.StateFlow

interface PlaylistRepository {
    val playlists: StateFlow<List<Playlist>>

    suspend fun createPlaylist(name: String): Playlist
    suspend fun renamePlaylist(playlistId: String, name: String)
    suspend fun deletePlaylist(playlistId: String)
    suspend fun addSong(playlistId: String, songId: String)
    suspend fun removeSong(playlistId: String, songId: String)
    suspend fun reorderSongs(playlistId: String, songIds: List<String>)
}
