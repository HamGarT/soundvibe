package com.hamgar.soundvibe.feature.albums.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hamgar.soundvibe.domain.model.AlbumWriteResult
import com.hamgar.soundvibe.domain.usecase.library.UpdateAlbumMetadataUseCase
import com.hamgar.soundvibe.domain.usecase.library.ObserveAlbumsUseCase
import com.hamgar.soundvibe.domain.usecase.playback.ObservePlaybackStateUseCase
import com.hamgar.soundvibe.domain.usecase.playback.PlayQueueUseCase
import com.hamgar.soundvibe.domain.usecase.playback.SetShuffleUseCase
import kotlin.random.Random
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * One album's tracks.
 *
 * Scoped to [albumId], handed in by Koin at navigation time, the same shape as
 * [com.hamgar.soundvibe.feature.playlists.detail.PlaylistDetailViewModel].
 *
 * The album is **looked up in the live list rather than passed in**: an album is derived from
 * the songs on the device, so a track edited, deleted or newly scanned somewhere else should
 * change what this screen shows. Handing the screen a snapshot at navigation time would freeze
 * it instead.
 */
class AlbumDetailViewModel(
    private val albumId: String,
    observeAlbums: ObserveAlbumsUseCase,
    observePlaybackState: ObservePlaybackStateUseCase,
    private val playQueue: PlayQueueUseCase,
    private val setShuffle: SetShuffleUseCase,
    private val updateAlbumMetadata: UpdateAlbumMetadataUseCase,
) : ViewModel() {

    private val editState = MutableStateFlow(EditState())

    val uiState: StateFlow<AlbumDetailUiState> =
        combine(observeAlbums(), observePlaybackState(), editState) { albums, playback, edit ->
            val album = albums.firstOrNull { it.id == albumId }
            AlbumDetailUiState(
                album = album,
                currentSongId = playback.currentSong?.id,
                // Only once there is a list to be absent from. Before the first emission every
                // album would look missing and the screen would pop itself on open.
                isMissing = albums.isNotEmpty() && album == null,
                isEditWarningVisible = edit.warningVisible,
                isEditorVisible = edit.editorVisible,
                isSavingAlbum = edit.saving,
                hasPickedCover = edit.cover != null,
                albumError = edit.error,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AlbumDetailUiState())

    /**
     * The pending edit.
     *
     * [cover] is held here between picking and saving because the two are separate taps: the
     * user chooses a picture, sees the form again, and may still change the name or cancel
     * outright. Bytes rather than a path — nothing is written anywhere until Save.
     */
    private data class EditState(
        val warningVisible: Boolean = false,
        val editorVisible: Boolean = false,
        val saving: Boolean = false,
        val cover: ByteArray? = null,
        val error: String? = null,
    )

    /** In order, from the top — shuffle off, since the button beside it is the other option. */
    fun onPlayAll() {
        val tracks = uiState.value.tracks
        if (tracks.isEmpty()) return
        setShuffle(false)
        playQueue(tracks, startIndex = 0)
    }

    /**
     * Shuffles the album.
     *
     * The flag goes on before the queue: `playQueue` preserves it, so the other order would
     * start track one in sequence and only shuffle from the second onwards. See the same note in
     * `PlaylistDetailViewModel.onShuffle`.
     */
    fun onShuffle() {
        val tracks = uiState.value.tracks
        if (tracks.isEmpty()) return
        setShuffle(true)
        playQueue(tracks, startIndex = Random.nextInt(tracks.size))
    }

    /** Opens the notice. The editor itself is only reached through it — see [onEditWarningConfirm]. */
    fun onEditTagsClick() {
        if (uiState.value.isEmpty) return
        editState.value = EditState(warningVisible = true)
    }

    /** The user has read what editing an album means. */
    fun onEditWarningConfirm() {
        editState.value = EditState(editorVisible = true)
    }

    fun onEditDismiss() {
        editState.value = EditState()
    }

    /**
     * Picks the cover now and writes it on Save, so the whole album is rewritten once rather
     * than once per field. A cancelled pick leaves the previous choice alone: it is not an
     * instruction to drop a picture already chosen.
     */
    fun onPickCover() {
        if (editState.value.saving) return
        viewModelScope.launch {
            val picked = runCatching { updateAlbumMetadata.pickCover() }.getOrNull()
            if (picked != null) editState.update { it.copy(cover = picked, error = null) }
        }
    }

    /**
     * Writes the name and the cover into every track.
     *
     * The editor closes only on a clean run. A partial result keeps it open with the reason,
     * because the album on screen has just become half one thing and half another and the
     * user is the only one who can decide what to do about it.
     */
    fun onSaveAlbum(name: String) {
        val tracks = uiState.value.tracks
        if (tracks.isEmpty() || editState.value.saving) return

        viewModelScope.launch {
            val cover = editState.value.cover
            editState.update { it.copy(saving = true, error = null) }

            val result = runCatching { updateAlbumMetadata(tracks, name, cover) }
                .getOrElse { AlbumWriteResult.Failed(it.message ?: "Unexpected error.") }

            editState.value = when (result) {
                is AlbumWriteResult.Success -> EditState()
                // The user's own answer to the system's dialog, not a failure to report back.
                AlbumWriteResult.Declined -> EditState()
                AlbumWriteResult.Unsupported -> EditState(
                    editorVisible = true,
                    cover = cover,
                    error = "Editing tags isn't supported on this platform yet.",
                )
                is AlbumWriteResult.Failed -> EditState(
                    editorVisible = true,
                    cover = cover,
                    error = result.reason,
                )
                is AlbumWriteResult.Partial -> EditState(
                    editorVisible = true,
                    cover = cover,
                    error = "${result.failedCount} of ${tracks.size} tracks couldn't be " +
                        "updated: ${result.reason}",
                )
            }
        }
    }

    /** Starts at the tapped row with the album as the queue, so what follows is the rest of
     *  the record rather than whatever was queued before. */
    fun onTrackClick(index: Int) {
        val tracks = uiState.value.tracks
        if (index !in tracks.indices) return
        playQueue(tracks, startIndex = index)
    }
}
