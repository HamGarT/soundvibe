package com.hamgar.soundvibe.feature.albums.detail

import com.hamgar.soundvibe.domain.model.Album
import com.hamgar.soundvibe.domain.model.Song

data class AlbumDetailUiState(
    val album: Album? = null,
    val currentSongId: String? = null,
    /** True once the library has loaded and this album is not in it — see the view model. */
    val isMissing: Boolean = false,
) {
    val tracks: List<Song> get() = album?.songs.orEmpty()
    val title: String get() = album?.title.orEmpty()
    val artist: String get() = album?.artist.orEmpty()
    val totalDurationMs: Long get() = tracks.sumOf { it.durationMs }
    val isEmpty: Boolean get() = tracks.isEmpty()
}
