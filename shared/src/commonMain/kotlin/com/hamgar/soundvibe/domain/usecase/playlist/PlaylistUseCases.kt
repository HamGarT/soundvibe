package com.hamgar.soundvibe.domain.usecase.playlist

import com.hamgar.soundvibe.domain.model.Playlist
import com.hamgar.soundvibe.domain.repository.PlaylistRepository
import kotlinx.coroutines.flow.StateFlow

class ObservePlaylistsUseCase(private val repository: PlaylistRepository) {
    operator fun invoke(): StateFlow<List<Playlist>> = repository.playlists
}

class CreatePlaylistUseCase(private val repository: PlaylistRepository) {
    suspend operator fun invoke(name: String): Playlist = repository.createPlaylist(name)
}

class DeletePlaylistUseCase(private val repository: PlaylistRepository) {
    suspend operator fun invoke(playlistId: String) = repository.deletePlaylist(playlistId)
}

class AddSongToPlaylistUseCase(private val repository: PlaylistRepository) {
    suspend operator fun invoke(playlistId: String, songId: String) =
        repository.addSong(playlistId, songId)
}

class RemoveSongFromPlaylistUseCase(private val repository: PlaylistRepository) {
    suspend operator fun invoke(playlistId: String, songId: String) =
        repository.removeSong(playlistId, songId)
}

class ReorderPlaylistUseCase(private val repository: PlaylistRepository) {
    suspend operator fun invoke(playlistId: String, songIds: List<String>) =
        repository.reorderSongs(playlistId, songIds)
}
