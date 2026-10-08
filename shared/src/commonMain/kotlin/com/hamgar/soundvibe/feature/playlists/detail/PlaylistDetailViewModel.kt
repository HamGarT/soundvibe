package com.hamgar.soundvibe.feature.playlists.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.usecase.library.ObserveSongsUseCase
import com.hamgar.soundvibe.domain.usecase.onlinemusic.ObserveOnlineTracksUseCase
import com.hamgar.soundvibe.domain.usecase.playback.ObservePlaybackStateUseCase
import com.hamgar.soundvibe.domain.usecase.playback.PlayQueueUseCase
import com.hamgar.soundvibe.domain.usecase.playback.SetShuffleUseCase
import com.hamgar.soundvibe.domain.usecase.playlist.DeletePlaylistUseCase
import com.hamgar.soundvibe.domain.usecase.playlist.ObservePlaylistsUseCase
import com.hamgar.soundvibe.domain.usecase.playlist.RemoveSongFromPlaylistUseCase
import com.hamgar.soundvibe.domain.usecase.playlist.RenamePlaylistUseCase
import kotlin.random.Random
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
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
    observeOnlineTracks: ObserveOnlineTracksUseCase,
    observePlaybackState: ObservePlaybackStateUseCase,
    private val playQueue: PlayQueueUseCase,
    private val setShuffle: SetShuffleUseCase,
    private val renamePlaylist: RenamePlaylistUseCase,
    private val deletePlaylist: DeletePlaylistUseCase,
    private val removeSong: RemoveSongFromPlaylistUseCase,
) : ViewModel() {

    /**
     * Everything this screen can have open, as one value.
     *
     * One flow rather than four: `combine` tops out at five typed arguments and three
     * are already spoken for, and these are mutually exclusive anyway — opening the
     * rename dialog closes the menu it came from.
     */
    private data class Modals(
        val menu: Boolean = false,
        val rename: Boolean = false,
        val delete: Boolean = false,
        /** The track a long press asked to take out of the crate, awaiting an answer. */
        val removing: Song? = null,
    )

    private val modals = MutableStateFlow(Modals())

    val uiState: StateFlow<PlaylistDetailUiState> = combine(
        observePlaylists(),
        observeSongs(),
        observeOnlineTracks(),
        observePlaybackState(),
        modals,
    ) { playlists, songs, onlineTracks, playback, open ->
        val playlist = playlists.firstOrNull { it.id == playlistId }
        // Indexed once rather than searched per id: a crate of 60 tracks over a library of a
        // few thousand is 60 lookups instead of 60 scans. The kept online snapshots are
        // included so a crate that mixes files and search results resolves both; without them
        // an online row would drop out exactly like a deleted file.
        val byId = (songs + onlineTracks).associateBy(Song::id)
        PlaylistDetailUiState(
            playlist = playlist,
            // `mapNotNull` in the crate's order, so the numbering matches how the user
            // arranged it, and ids whose file is gone simply drop out rather than leaving a
            // blank row that cannot be played.
            tracks = playlist?.songIds?.mapNotNull(byId::get).orEmpty(),
            currentSongId = playback.currentSong?.id,
            isMenuVisible = open.menu,
            isRenaming = open.rename,
            isConfirmingDelete = open.delete,
            // Held as the track rather than as its id, because the dialog names it —
            // and a track removed from under the dialog would leave the id pointing at
            // nothing to name.
            pendingRemoval = open.removing,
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
        modals.value = Modals(menu = true)
    }

    fun onMenuDismiss() {
        modals.value = Modals()
    }

    /* ── Taking a track out ───────────────────────────────────────────────── */

    /**
     * A long press on a row asks to take that track out of the crate.
     *
     * A press rather than a button on every row: the row already carries a number, a
     * cover, two lines of type and a duration, and a fifth thing on it would be there
     * a hundred times over to be used once. The confirm step is what makes the gesture
     * safe to discover by accident.
     */
    fun onTrackLongPress(song: Song) {
        modals.value = Modals(removing = song)
    }

    fun onRemoveDismiss() {
        modals.update { it.copy(removing = null) }
    }

    /**
     * Takes the track out of this crate. The file stays on the device — this is a list
     * of ids, and removing one from it is not a delete.
     */
    fun onRemoveConfirm() {
        val song = modals.value.removing ?: return
        modals.update { it.copy(removing = null) }
        viewModelScope.launch { removeSong(playlistId, song.id) }
    }

    /* ── Rename ───────────────────────────────────────────────────────────── */

    /** Closes the menu on the way, so the dialog is not stacked over a sheet it replaced. */
    fun onRenameClick() {
        modals.value = Modals(rename = true)
    }

    fun onRenameDismiss() {
        modals.update { it.copy(rename = false) }
    }

    fun onRenameConfirm(name: String) {
        modals.update { it.copy(rename = false) }
        viewModelScope.launch { renamePlaylist(playlistId, name) }
    }

    /* ── Delete ───────────────────────────────────────────────────────────── */

    fun onDeleteClick() {
        modals.value = Modals(delete = true)
    }

    fun onDeleteDismiss() {
        modals.update { it.copy(delete = false) }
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
