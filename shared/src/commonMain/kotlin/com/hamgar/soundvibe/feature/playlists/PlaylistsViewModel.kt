package com.hamgar.soundvibe.feature.playlists

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hamgar.soundvibe.domain.model.Album
import com.hamgar.soundvibe.domain.model.AppSettings
import com.hamgar.soundvibe.domain.model.Playlist
import com.hamgar.soundvibe.domain.model.LIKED_SONGS_ID
import com.hamgar.soundvibe.domain.model.ShelfGridStyle
import com.hamgar.soundvibe.domain.model.ShelfViewMode
import com.hamgar.soundvibe.domain.model.crateCovers
import com.hamgar.soundvibe.domain.model.crateStackCovers
import com.hamgar.soundvibe.domain.usecase.library.ObserveAlbumsUseCase
import com.hamgar.soundvibe.domain.usecase.library.ObserveSongsUseCase
import com.hamgar.soundvibe.domain.usecase.library.ScanLibraryUseCase
import com.hamgar.soundvibe.domain.usecase.onlinemusic.ObserveOnlineTracksUseCase
import com.hamgar.soundvibe.domain.usecase.playlist.CreatePlaylistUseCase
import com.hamgar.soundvibe.domain.usecase.playlist.ObservePlaylistsUseCase
import com.hamgar.soundvibe.domain.usecase.settings.ObserveSettingsUseCase
import com.hamgar.soundvibe.domain.usecase.settings.UpdateSettingsUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class PlaylistsViewModel(
    observePlaylists: ObservePlaylistsUseCase,
    observeSongs: ObserveSongsUseCase,
    observeOnlineTracks: ObserveOnlineTracksUseCase,
    observeAlbums: ObserveAlbumsUseCase,
    private val createPlaylist: CreatePlaylistUseCase,
    private val scanLibrary: ScanLibraryUseCase,
    observeSettings: ObserveSettingsUseCase,
    private val updateSettings: UpdateSettingsUseCase,
) : ViewModel() {

    /**
     * Everything the screen itself owns, as one flow.
     *
     * Folded into a single object rather than kept as four: `combine`'s typed overloads stop at
     * five arguments, and the two data sources plus the settings already take three of those.
     *
     * The shelf layouts are deliberately *not* here any more. They live in [AppSettings], and
     * this holds only what is genuinely about this visit to the screen: which tab, the search
     * field, a refresh in flight, and whether the options sheet is open.
     */
    private data class Controls(
        val tab: CratesTab = CratesTab.CRATES,
        val isSearchOpen: Boolean = false,
        val query: String = "",
        val isRefreshing: Boolean = false,
        val optionsSheetVisible: Boolean = false,
    )

    private val controls = MutableStateFlow(Controls())

    /** The stored layout of the shelf [tab] is showing. */
    private fun AppSettings.viewModeFor(tab: CratesTab): ShelfViewMode = when (tab) {
        CratesTab.CRATES -> cratesViewMode
        CratesTab.ALBUMS -> albumsViewMode
    }

    private fun AppSettings.gridStyleFor(tab: CratesTab): ShelfGridStyle = when (tab) {
        CratesTab.CRATES -> cratesGridStyle
        CratesTab.ALBUMS -> albumsGridStyle
    }

    /**
     * The crates and the cover each of them falls back to, from one collection of both
     * sources.
     *
     * One combine rather than two arms of the outer one, so a crate and its cover are
     * always the same age: read separately, a crate added to a moment ago could arrive
     * beside a cover map that has not heard of it yet, and the tile would show its flat
     * fill before settling on the picture.
     *
     * Covers resolve against the library *and* the online snapshot store: a crate ends on the
     * last track added to it, which may be an internet track the library has never heard of.
     */
    private val cratesWithCovers = combine(
        observePlaylists(),
        observeSongs(),
        observeOnlineTracks(),
    ) { crates, songs, onlineTracks ->
        Triple(crates, crateCovers(crates, songs + onlineTracks), crateStackCovers(crates, songs + onlineTracks))
    }

    val uiState: StateFlow<PlaylistsUiState> = combine(
        cratesWithCovers,
        observeAlbums(),
        controls,
        observeSettings(),
    ) { (playlists, covers, stackCovers), albums, own, settings ->
        val term = own.query.trim()
        PlaylistsUiState(
            likedSongsCount = playlists.firstOrNull { it.id == LIKED_SONGS_ID }?.trackCount ?: 0,
            playlists = playlists.filter { it.id != LIKED_SONGS_ID && it.matches(term) }
                .sortedByDescending { it.trackCount },
            crateCovers = covers,
            crateStackCovers = stackCovers,
            albums = albums.filter { it.matches(term) },
            tab = own.tab,
            isSearchOpen = own.isSearchOpen,
            query = own.query,
            isRefreshing = own.isRefreshing,
            // The showing shelf's own layout — the screen never sees the other one's.
            viewMode = settings.viewModeFor(own.tab),
            gridStyle = settings.gridStyleFor(own.tab),
            isOptionsSheetVisible = own.optionsSheetVisible,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlaylistsUiState())

    fun onTabSelected(tab: CratesTab) {
        controls.update { it.copy(tab = tab) }
    }

    fun onOpenOptions() {
        controls.update { it.copy(optionsSheetVisible = true) }
    }

    fun onOptionsDismiss() {
        controls.update { it.copy(optionsSheetVisible = false) }
    }

    /**
     * Sets the layout **of the shelf currently showing**, leaving the other one as it was, and
     * stores it — this outlives the screen and the process.
     *
     * The sheet stays open. Both settings are about what is behind it, the change is visible
     * through the scrim as it happens, and closing on the first tap would mean reopening the
     * sheet to try the grid style after choosing the grid.
     */
    fun onViewModeSelected(mode: ShelfViewMode) {
        val tab = controls.value.tab
        updateSettings { settings ->
            when (tab) {
                CratesTab.CRATES -> settings.copy(cratesViewMode = mode)
                CratesTab.ALBUMS -> settings.copy(albumsViewMode = mode)
            }
        }
    }

    /** The same, for the grid's style — see [ShelfGridStyle]. */
    fun onGridStyleSelected(style: ShelfGridStyle) {
        val tab = controls.value.tab
        updateSettings { settings ->
            when (tab) {
                CratesTab.CRATES -> settings.copy(cratesGridStyle = style)
                CratesTab.ALBUMS -> settings.copy(albumsGridStyle = style)
            }
        }
    }

    /**
     * Re-reads the device, which is where the albums shelf comes from.
     *
     * Left enabled on the crates shelf too, though crates live in the local database and are
     * already observed live — a gesture that works on one tab and dies under your finger on the
     * other would read as a bug. It is not idle work there either: a crate's tracks are resolved
     * against the library, so a rescan is what makes a crate stop hiding tracks whose files were
     * added or restored outside the app.
     */
    fun onRefresh() {
        if (controls.value.isRefreshing) return
        controls.update { it.copy(isRefreshing = true) }
        viewModelScope.launch {
            scanLibrary()
            controls.update { it.copy(isRefreshing = false) }
        }
    }

    /**
     * Opens the field, or closes it **and clears the term**.
     *
     * Keeping the query while hiding the field would leave both shelves silently filtered with
     * nothing on screen to say why — the same reason Songs clears on close.
     */
    fun onToggleSearch() {
        controls.update {
            val opening = !it.isSearchOpen
            it.copy(isSearchOpen = opening, query = if (opening) it.query else "")
        }
    }

    /**
     * One term over both shelves, deliberately: it is not cleared when the tab changes, so a
     * search that finds nothing under Crates can be answered by tapping Albums rather than by
     * typing it again. The shelf that is not showing is filtered too, for the same reason.
     */
    fun onQueryChange(value: String) {
        controls.update { it.copy(query = value) }
    }

    fun onCreatePlaylist(name: String) {
        viewModelScope.launch { createPlaylist(name) }
    }
}

private fun Playlist.matches(term: String): Boolean =
    term.isEmpty() || name.contains(term, ignoreCase = true)

/**
 * Title, artist, or any track on it.
 *
 * Track titles are included because the question behind a search here is usually "where does
 * this song live" — an album that contains the searched-for track is a useful answer even when
 * neither its title nor its artist says the word.
 */
private fun Album.matches(term: String): Boolean = term.isEmpty() ||
    title.contains(term, ignoreCase = true) ||
    artist.contains(term, ignoreCase = true) ||
    songs.any { it.title.contains(term, ignoreCase = true) }
