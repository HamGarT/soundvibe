package com.hamgar.soundvibe.feature.albums.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hamgar.soundvibe.domain.usecase.library.ObserveAlbumsUseCase
import com.hamgar.soundvibe.domain.usecase.playback.ObservePlaybackStateUseCase
import com.hamgar.soundvibe.domain.usecase.playback.PlayQueueUseCase
import com.hamgar.soundvibe.domain.usecase.playback.SetShuffleUseCase
import kotlin.random.Random
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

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
) : ViewModel() {

    val uiState: StateFlow<AlbumDetailUiState> =
        combine(observeAlbums(), observePlaybackState()) { albums, playback ->
            val album = albums.firstOrNull { it.id == albumId }
            AlbumDetailUiState(
                album = album,
                currentSongId = playback.currentSong?.id,
                // Only once there is a list to be absent from. Before the first emission every
                // album would look missing and the screen would pop itself on open.
                isMissing = albums.isNotEmpty() && album == null,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AlbumDetailUiState())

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

    /** Starts at the tapped row with the album as the queue, so what follows is the rest of
     *  the record rather than whatever was queued before. */
    fun onTrackClick(index: Int) {
        val tracks = uiState.value.tracks
        if (index !in tracks.indices) return
        playQueue(tracks, startIndex = index)
    }
}
