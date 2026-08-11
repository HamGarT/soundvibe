package com.hamgar.soundvibe.feature.playlists.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.usecase.library.ObserveSongsUseCase
import com.hamgar.soundvibe.domain.usecase.playback.ObservePlaybackStateUseCase
import com.hamgar.soundvibe.domain.usecase.playback.PlayQueueUseCase
import com.hamgar.soundvibe.domain.usecase.playback.SetShuffleUseCase
import com.hamgar.soundvibe.domain.usecase.playlist.DeletePlaylistUseCase
import com.hamgar.soundvibe.domain.usecase.playlist.ObservePlaylistsUseCase
import com.hamgar.soundvibe.domain.usecase.playlist.RenamePlaylistUseCase
import kotlin.random.Random
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * One crate's contents.
 *
 * Scoped to [playlistId], which Koin supplies at navigation time
 * (`koinViewModel { parametersOf(id) }`) — the crate a screen instance is showing never
 * changes, so it is a constructor argument rather than state.
 *
 * The tracks are **joined here rather than stored**: a [com.hamgar.soundvibe.domain.model.Playlist]
 * holds song *ids*, and the library is the only thing that knows what a given id currently
 * resolves to. Doing the join against the live library flow means a track edited or deleted
 * elsewhere is reflected here without the playlist repository knowing anything about files.
 */
class PlaylistDetailViewModel(
    private val playlistId: String,
    observePlaylists: ObservePlaylistsUseCase,
    observeSongs: ObserveSongsUseCase,
    observePlaybackState: ObservePlaybackStateUseCase,
    private val playQueue: PlayQueueUseCase,
    private val setShuffle: SetShuffleUseCase,
    private val renamePlaylist: RenamePlaylistUseCase,
    private val deletePlaylist: DeletePlaylistUseCase,
) : ViewModel() {

    private val isMenuVisible = MutableStateFlow(false)
    private val isRenaming = MutableStateFlow(false)
    private val isConfirmingDelete = MutableStateFlow(false)

    val uiState: StateFlow<PlaylistDetailUiState> = combine(
        observePlaylists(),
        observeSongs(),
        observePlaybackState(),
        // Three booleans as one flow: `combine` tops out at five arguments before it falls
        // back to the vararg overload, which loses the typed destructuring below.
        combine(isMenuVisible, isRenaming, isConfirmingDelete) { menu, rename, delete ->
            Triple(menu, rename, delete)
        },
    ) { playlists, songs, playback, dialogs ->
        val playlist = playlists.firstOrNull { it.id == playlistId }
        // Indexed once rather than searched per id: a crate of 60 tracks over a library of a
        // few thousand is 60 lookups instead of 60 scans.
        val byId = songs.associateBy(Song::id)
        PlaylistDetailUiState(
            playlist = playlist,
            // `mapNotNull` in the crate's order, so the numbering matches how the user
            // arranged it, and ids whose file is gone simply drop out rather than leaving a
            // blank row that cannot be played.
            tracks = playlist?.songIds?.mapNotNull(byId::get).orEmpty(),
            currentSongId = playback.currentSong?.id,
            isMenuVisible = dialogs.first,
            isRenaming = dialogs.second,
            isConfirmingDelete = dialogs.third,
            // Only once there is a list to be absent from — before the first emission every
            // crate would look deleted, and the screen would pop itself on open.
            isMissing = playlists.isNotEmpty() && playlist == null,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlaylistDetailUiState())

    /** Plays the crate from the top, in order — shuffle off, since "Play all" is the
     *  in-order option and the button beside it is the other one. */
    fun onPlayAll() {
        val tracks = uiState.value.tracks
        if (tracks.isEmpty()) return
        setShuffle(false)
        playQueue(tracks, startIndex = 0)
    }

    /**
     * Shuffles the crate.
     *
     * The queue keeps the crate's order and picks randomly *within* it — that is what the
     * shuffle flag means to `QueueManager` — so only the starting track needs randomising
     * here. Setting the flag before the queue matters: `playQueue` preserves it, so doing it
     * the other way round would start the first track in order and only shuffle from the
     * second onwards.
     */
    fun onShuffle() {
        val tracks = uiState.value.tracks
        if (tracks.isEmpty()) return
        setShuffle(true)
        playQueue(tracks, startIndex = Random.nextInt(tracks.size))
    }

    /** Starts at the tapped row, with the whole crate as the queue — so what follows is the
     *  rest of the crate rather than whatever was playing before. */
    fun onTrackClick(index: Int) {
        val tracks = uiState.value.tracks
        if (index !in tracks.indices) return
        playQueue(tracks, startIndex = index)
    }

    fun onMenuClick() {
        isMenuVisible.value = true
    }

    fun onMenuDismiss() {
        isMenuVisible.value = false
    }

    /* ── Rename ───────────────────────────────────────────────────────────── */

    /** Closes the menu on the way, so the dialog is not stacked over a sheet it replaced. */
    fun onRenameClick() {
        isMenuVisible.value = false
        isRenaming.value = true
    }

    fun onRenameDismiss() {
        isRenaming.value = false
    }

    fun onRenameConfirm(name: String) {
        isRenaming.value = false
        viewModelScope.launch { renamePlaylist(playlistId, name) }
    }

    /* ── Delete ───────────────────────────────────────────────────────────── */

    fun onDeleteClick() {
        isMenuVisible.value = false
        isConfirmingDelete.value = true
    }

    fun onDeleteDismiss() {
        isConfirmingDelete.value = false
    }

    /**
     * Deletes the crate — not the files in it.
     *
     * Nothing here navigates: the crate leaving the repository is what sets `isMissing`, and
     * the screen pops on that. It therefore also pops when the crate is deleted from
     * somewhere else, which a `onDeleted` callback fired from this method would not do.
     */
    fun onDeletePlaylist() {
        viewModelScope.launch {
            deletePlaylist(playlistId)
        }
    }
}
