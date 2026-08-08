package com.hamgar.soundvibe.feature.playlists

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hamgar.soundvibe.domain.usecase.playlist.CreatePlaylistUseCase
import com.hamgar.soundvibe.domain.usecase.playlist.ObservePlaylistsUseCase
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class PlaylistsViewModel(
    observePlaylists: ObservePlaylistsUseCase,
    private val createPlaylist: CreatePlaylistUseCase,
) : ViewModel() {

    val uiState: StateFlow<PlaylistsUiState> = observePlaylists()
        .map { PlaylistsUiState(playlists = it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlaylistsUiState())

    fun onCreatePlaylist(name: String) {
        viewModelScope.launch { createPlaylist(name) }
    }
}
