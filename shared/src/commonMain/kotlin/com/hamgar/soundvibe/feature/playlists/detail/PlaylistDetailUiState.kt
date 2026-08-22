package com.hamgar.soundvibe.feature.playlists.detail

import com.hamgar.soundvibe.domain.model.Playlist
import com.hamgar.soundvibe.domain.model.Song

data class PlaylistDetailUiState(
    val playlist: Playlist? = null,
    /**
     * The crate's songs, resolved against the library and in the crate's own order.
     *
     * Shorter than `playlist.songIds` when the crate references a file that has since been
     * deleted from the device — see [PlaylistDetailViewModel].
     */
    val tracks: List<Song> = emptyList(),
    /** Highlights the row that is playing. Null when the player is idle. */
    val currentSongId: String? = null,
    val isMenuVisible: Boolean = false,
    val isRenaming: Boolean = false,
    val isConfirmingDelete: Boolean = false,
    /** The track a long press offered to take out of the crate, while it is being asked
     *  about. Null the rest of the time. */
    val pendingRemoval: Song? = null,
    /** True once the library has loaded and the crate still is not in it — deleted, either
     *  from this screen's own menu or elsewhere. */
    val isMissing: Boolean = false,
) {
    val name: String get() = playlist?.name.orEmpty()

    val totalDurationMs: Long get() = tracks.sumOf { it.durationMs }

    val isEmpty: Boolean get() = tracks.isEmpty()

    /** The crate lists songs the library cannot resolve — their files are not on this device.
     *  True of every seeded sample crate, whose ids are placeholders (see `SampleContent`). */
    val hasUnresolvedTracks: Boolean
        get() = tracks.size < (playlist?.songIds?.size ?: 0)
}
