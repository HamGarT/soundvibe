package com.hamgar.soundvibe.feature.songs

import com.hamgar.soundvibe.domain.model.AudioFormat
import com.hamgar.soundvibe.domain.model.Song

/**
 * Declaration order is the order the sort label cycles through, so it matches the
 * TITLE / SIZE / ADDED reading in the design.
 *
 * [ADDED] means newest first — it is the default, since the tracks someone just put on the
 * device are the ones they are looking for.
 */
enum class SongSortOrder { TITLE, SIZE, ADDED }

data class SongsUiState(
    val songs: List<Song> = emptyList(),
    val isLoading: Boolean = false,
    val isRescanning: Boolean = false,
    val permissionDenied: Boolean = false,
    /** The OS will not show the prompt again, so the only way back is the app settings. */
    val permissionPermanentlyDenied: Boolean = false,
    val formatFilter: AudioFormat? = null,
    val sortOrder: SongSortOrder = SongSortOrder.ADDED,
    /** Whether the search field is showing. Separate from the term being non-empty, so an
     *  opened-but-empty field stays open. */
    val isSearchOpen: Boolean = false,
    val searchQuery: String = "",
    /**
     * Ids of the selected tracks, not the [Song]s themselves.
     *
     * Ids survive the list being re-sorted, re-filtered or refreshed by a rescan, and they
     * cannot go stale the way a held copy of a row would.
     */
    val selectedIds: Set<String> = emptySet(),
    /** True while the delete is in flight, including the Android consent dialog. */
    val isDeleting: Boolean = false,
    val showDeleteConfirmation: Boolean = false,
) {
    val storageUsedBytes: Long get() = songs.sumOf { it.sizeBytes }

    /**
     * Whether the screen is in selection mode.
     *
     * Derived from the selection being non-empty rather than held as its own flag, so the two
     * cannot disagree — there is no such thing as selection mode with nothing selected, and
     * clearing the last row is what leaves the mode.
     */
    val isSelecting: Boolean get() = selectedIds.isNotEmpty()

    val selectedCount: Int get() = selectedIds.size

    /** Only counts what is on screen, so it tracks the visible list under an active filter. */
    val allVisibleSelected: Boolean
        get() = songs.isNotEmpty() && songs.all { it.id in selectedIds }

    val selectedSongs: List<Song> get() = songs.filter { it.id in selectedIds }

    val selectedSizeBytes: Long get() = selectedSongs.sumOf { it.sizeBytes }

    /** True when the list is empty *because of the search*, which needs a different message
     *  from a library that has nothing in it at all. */
    val isSearchEmpty: Boolean get() = songs.isEmpty() && searchQuery.isNotBlank()
}
