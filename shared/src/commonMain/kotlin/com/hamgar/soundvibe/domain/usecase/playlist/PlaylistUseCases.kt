package com.hamgar.soundvibe.domain.usecase.playlist

import com.hamgar.soundvibe.domain.model.Playlist
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.model.isOnline
import com.hamgar.soundvibe.domain.repository.OnlineTrackRepository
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

/** What happened when a track was dropped into a crate, so the UI can say so honestly. */
enum class AddToPlaylistResult { Added, AlreadyPresent }

/**
 * Puts a track in a crate, whether it lives on the device or on the internet.
 *
 * The one place an online track becomes durable. A raw [PlaylistRepository] only ever saw a
 * song id, which was enough while every track was a file the library could look up again. An
 * online track has no library behind it, so its facts have to be written down at exactly the
 * moment it is kept — right before the id that points at them.
 *
 * Duplicates are refused here rather than in the database. The local-only behaviour allowed the
 * same file twice (see `playlistSong.position`), but an online track has no such history and a
 * second copy of a result is always a mis-tap, so one rule for both: if the crate already
 * holds this track, nothing happens and the caller is told.
 */
class AddSongToPlaylistUseCase(
    private val repository: PlaylistRepository,
    private val onlineTracks: OnlineTrackRepository,
) {
    suspend operator fun invoke(playlistId: String, song: Song): AddToPlaylistResult {
        val alreadyThere = repository.playlists.value
            .any { it.id == playlistId && song.id in it.songIds }
        if (alreadyThere) return AddToPlaylistResult.AlreadyPresent

        // Before the id is stored, never after: a crash between the two would leave a crate
        // holding a reference to a track the app can no longer describe.
        if (song.isOnline) onlineTracks.save(song)
        repository.addSong(playlistId, song.id)
        return AddToPlaylistResult.Added
    }
}

class RemoveSongFromPlaylistUseCase(private val repository: PlaylistRepository) {
    suspend operator fun invoke(playlistId: String, songId: String) =
        repository.removeSong(playlistId, songId)
}

class ReorderPlaylistUseCase(private val repository: PlaylistRepository) {
    suspend operator fun invoke(playlistId: String, songIds: List<String>) =
        repository.reorderSongs(playlistId, songIds)
}
