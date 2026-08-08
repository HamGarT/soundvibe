package com.hamgar.soundvibe.feature.nowplaying.library

import com.hamgar.soundvibe.domain.model.Album

data class NowPlayingLibraryUiState(
    val albums: List<Album> = emptyList(),
    val isLoading: Boolean = false,
)
