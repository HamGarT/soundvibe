package com.hamgar.soundvibe.feature.albums.detail

import com.hamgar.soundvibe.domain.model.Album
import com.hamgar.soundvibe.domain.model.Song

data class AlbumDetailUiState(
    val album: Album? = null,
    val currentSongId: String? = null,
    /** True once the library has loaded and this album is not in it — see the view model. */
    val isMissing: Boolean = false,
    /**
     * The notice that stands in front of the editor.
     *
     * Shown before the form rather than inside it because of what it has to say: an album is
     * not a record that can be edited, it is a grouping derived from the tracks, so editing it
     * writes into every one of them. That is a thing to agree to beforehand, not to read
     * afterwards.
     */
    val isEditWarningVisible: Boolean = false,
    val isEditorVisible: Boolean = false,
    val isSavingAlbum: Boolean = false,
    /** True once a new cover has been picked and is waiting for Save. */
    val hasPickedCover: Boolean = false,
    /** A failed or partly failed write, for the editor to show. */
    val albumError: String? = null,
) {
    val tracks: List<Song> get() = album?.songs.orEmpty()
    val title: String get() = album?.title.orEmpty()
    val artist: String get() = album?.artist.orEmpty()
    val totalDurationMs: Long get() = tracks.sumOf { it.durationMs }
    val isEmpty: Boolean get() = tracks.isEmpty()
}
