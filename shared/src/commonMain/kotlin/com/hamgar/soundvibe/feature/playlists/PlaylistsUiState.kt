package com.hamgar.soundvibe.feature.playlists

import com.hamgar.soundvibe.domain.model.Album
import com.hamgar.soundvibe.domain.model.Playlist

data class PlaylistsUiState(
    /** Already filtered by [query] — see the view model. */
    val playlists: List<Playlist> = emptyList(),
    /** Already filtered by [query] — see the view model. */
    val albums: List<Album> = emptyList(),
    /**
     * Which shelf is showing. Held here rather than in the composable so it survives the pane
     * being torn down and rebuilt — and so the screen has one source of truth, not two.
     */
    val tab: CratesTab = CratesTab.CRATES,
    /** The field is only on screen while the masthead's glyph is toggled on. */
    val isSearchOpen: Boolean = false,
    val query: String = "",
    /** A device rescan started by the pull gesture is running. */
    val isRefreshing: Boolean = false,
) {
    /** An empty shelf reads differently when it is empty *because* of the search box. */
    val isSearching: Boolean get() = query.isNotBlank()
}
