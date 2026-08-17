package com.hamgar.soundvibe.feature.playlists

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hamgar.soundvibe.domain.model.Album
import com.hamgar.soundvibe.domain.model.Playlist
import com.hamgar.soundvibe.domain.usecase.library.ObserveAlbumsUseCase
import com.hamgar.soundvibe.domain.usecase.library.ScanLibraryUseCase
import com.hamgar.soundvibe.domain.usecase.playlist.CreatePlaylistUseCase
import com.hamgar.soundvibe.domain.usecase.playlist.ObservePlaylistsUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class PlaylistsViewModel(
    observePlaylists: ObservePlaylistsUseCase,
    observeAlbums: ObserveAlbumsUseCase,
    private val createPlaylist: CreatePlaylistUseCase,
    private val scanLibrary: ScanLibraryUseCase,
) : ViewModel() {

    /**
     * Everything the screen itself owns, as one flow.
     *
     * Folded into a single object rather than kept as four: `combine`'s typed overloads stop at
     * five arguments, and the two data sources already take two of those.
     */
    private data class Controls(
        val tab: CratesTab = CratesTab.CRATES,
        val isSearchOpen: Boolean = false,
        val query: String = "",
        val isRefreshing: Boolean = false,
    )

    private val controls = MutableStateFlow(Controls())

    val uiState: StateFlow<PlaylistsUiState> = combine(
        observePlaylists(),
        observeAlbums(),
        controls,
    ) { playlists, albums, own ->
        val term = own.query.trim()
        PlaylistsUiState(
            playlists = playlists.filter { it.matches(term) },
            albums = albums.filter { it.matches(term) },
            tab = own.tab,
            isSearchOpen = own.isSearchOpen,
            query = own.query,
            isRefreshing = own.isRefreshing,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlaylistsUiState())

    fun onTabSelected(tab: CratesTab) {
        controls.update { it.copy(tab = tab) }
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
