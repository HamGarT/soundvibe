package com.hamgar.soundvibe.feature.playlists

import com.hamgar.soundvibe.domain.model.Playlist

data class PlaylistsUiState(
    val playlists: List<Playlist> = emptyList(),
)
