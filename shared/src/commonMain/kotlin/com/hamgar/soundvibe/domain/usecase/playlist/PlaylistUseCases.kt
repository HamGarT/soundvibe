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

class RenamePlaylistUseCase(private val repository: PlaylistRepository) {
    /** Trimmed here rather than at the call site, so every entry point gets the same rule.
     *  A blank name is dropped: the dialog disables its confirm on one, and a rename that
     *  silently emptied a crate's name would be worse than doing nothing. */
    suspend operator fun invoke(playlistId: String, name: String) {
        val trimmed = name.trim()
        if (trimmed.isNotEmpty()) repository.renamePlaylist(playlistId, trimmed)
    }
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
