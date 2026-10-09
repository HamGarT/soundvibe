package com.hamgar.soundvibe.feature.discovery

import com.hamgar.soundvibe.domain.model.DiscoveryCategory
import com.hamgar.soundvibe.domain.model.OnlineSearchRow

/**
 * What a discovery category page is showing.
 *
 * The search response is split into the four shapes the page shelves: playable [songs], album
 * and single collections, playlists, and artists. A shelf with an empty list is simply not
 * drawn, so the page grows and shrinks with what the internet actually returned rather than
 * reserving space for sections it cannot fill.
 */
data class DiscoveryCategoryUiState(
    val category: DiscoveryCategory? = null,
    val songs: List<OnlineSearchRow.Track> = emptyList(),
    val albums: List<OnlineSearchRow.Collection> = emptyList(),
    val playlists: List<OnlineSearchRow.Collection> = emptyList(),
    val artists: List<OnlineSearchRow.Artist> = emptyList(),
    val isLoading: Boolean = false,
    val hasError: Boolean = false,
    /** True once a fetch has finished, either way — keeps "loading" and "nothing here" apart. */
    val hasLoaded: Boolean = false,
    val currentSongId: String? = null,
) {
    /** A finished fetch that returned nothing at all, in any section. */
    val isEmpty: Boolean
        get() = hasLoaded && !isLoading && !hasError &&
            songs.isEmpty() && albums.isEmpty() && playlists.isEmpty() && artists.isEmpty()
}
