package com.hamgar.soundvibe.feature.playlists

import com.hamgar.soundvibe.domain.model.Album
import com.hamgar.soundvibe.domain.model.Playlist
import com.hamgar.soundvibe.domain.model.ShelfGridStyle
import com.hamgar.soundvibe.domain.model.ShelfViewMode
import com.hamgar.soundvibe.domain.model.SongArtwork

data class PlaylistsUiState(
    val likedSongsCount: Int = 0,
    /** Already filtered by [query] — see the view model. */
    val playlists: List<Playlist> = emptyList(),
    /** Already filtered by [query] — see the view model. */
    val albums: List<Album> = emptyList(),
    /**
     * The art each crate wears when no cover has been set on it — the newest track in it
     * that the library still has. See [com.hamgar.soundvibe.domain.model.crateCovers].
     */
    val crateCovers: Map<String, SongArtwork> = emptyMap(),
    /** Up to three track covers per crate, newest first, for the cards in a stacked tile. */
    val crateStackCovers: Map<String, List<SongArtwork>> = emptyMap(),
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
    /**
     * Grid or list **for the shelf [tab] is showing** — see [ShelfViewMode].
     *
     * One value rather than both shelves' modes, because everything that reads it is about the
     * shelf on screen: the pane being laid out, and the glyph in the masthead that offers the
     * other layout. Which of the two it came from is the view model's business.
     *
     * Stored, not session state: a layout chosen deliberately should still be there tomorrow.
     * It lives in [com.hamgar.soundvibe.domain.model.AppSettings] with the rest of the
     * appearance preferences, one value per shelf.
     */
    val viewMode: ShelfViewMode = ShelfViewMode.GRID,
    /** How that shelf's grid is drawn, when it is a grid — see [ShelfGridStyle]. */
    val gridStyle: ShelfGridStyle = ShelfGridStyle.FLUSH,
    /** The display options sheet, opened from the masthead's sliders. */
    val isOptionsSheetVisible: Boolean = false,
) {
    /** An empty shelf reads differently when it is empty *because* of the search box. */
    val isSearching: Boolean get() = query.isNotBlank()
}
