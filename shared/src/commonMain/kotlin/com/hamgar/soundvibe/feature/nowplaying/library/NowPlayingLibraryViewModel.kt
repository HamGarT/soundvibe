package com.hamgar.soundvibe.feature.nowplaying.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hamgar.soundvibe.domain.model.Album
import com.hamgar.soundvibe.domain.usecase.library.ObserveAlbumsUseCase
import com.hamgar.soundvibe.domain.usecase.playback.PlayQueueUseCase
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** The "Library" tab of Now Playing: a 2-up grid of album covers. Tapping an album
 *  queues its tracks in order and starts playback from the first. */
class NowPlayingLibraryViewModel(
    observeAlbums: ObserveAlbumsUseCase,
    private val playQueue: PlayQueueUseCase,
) : ViewModel() {

    val uiState: StateFlow<NowPlayingLibraryUiState> = observeAlbums()
        .map { albums -> NowPlayingLibraryUiState(albums = albums, isLoading = false) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NowPlayingLibraryUiState(isLoading = true))

    fun onAlbumClick(album: Album) {
        if (album.songs.isEmpty()) return
        playQueue(album.songs, 0)
    }
}
