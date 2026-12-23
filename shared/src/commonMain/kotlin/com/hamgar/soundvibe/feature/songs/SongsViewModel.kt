package com.hamgar.soundvibe.feature.songs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hamgar.soundvibe.core.permissions.PermissionController
import com.hamgar.soundvibe.core.permissions.PermissionStatus
import com.hamgar.soundvibe.domain.model.AudioFormat
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.usecase.library.DeleteSongsUseCase
import com.hamgar.soundvibe.domain.usecase.library.ObserveSongsUseCase
import com.hamgar.soundvibe.domain.usecase.library.ScanLibraryUseCase
import com.hamgar.soundvibe.domain.usecase.playback.PlayQueueUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Every song on the device — the flat "Songs" screen, as opposed to the 2-up album
 *  grid inside Now Playing's Library tab (see [com.hamgar.soundvibe.feature.nowplaying.library]). */

//Flow (Cold & Stateless): Just a stream of data over time. It does not store or remember its last value. If nobody is actively collecting/listening to it, no code runs and no values are held in memory.
//StateFlow (Hot & Stateful): A specialized Flow that always holds and remembers a current value (accessed via .value). It acts like a state container that also emits updates whenever that value changes.
class SongsViewModel(
    observeSongs: ObserveSongsUseCase,
    private val scanLibrary: ScanLibraryUseCase,
    private val playQueue: PlayQueueUseCase,
    private val permissionController: PermissionController,
    private val deleteSongs: DeleteSongsUseCase,
) : ViewModel() {

    private val isLoading = MutableStateFlow(false)
    private val isRescanning = MutableStateFlow(false)
    private val permissionDenied = MutableStateFlow(false)
    private val permissionPermanentlyDenied = MutableStateFlow(false)
    private val formatFilter = MutableStateFlow<AudioFormat?>(null)
    private val sortOrder = MutableStateFlow(SongSortOrder.ADDED)
    private val isSearchOpen = MutableStateFlow(false)
    private val searchQuery = MutableStateFlow("")
    private val selectedIds = MutableStateFlow<Set<String>>(emptySet())
    private val isDeleting = MutableStateFlow(false)
    private val showDeleteConfirmation = MutableStateFlow(false)

    private val filters = combine(formatFilter, sortOrder, isSearchOpen, searchQuery) {
            format, sort, searchOpen, query ->
        Filters(format, sort, searchOpen, query)
    }
    private val flags = combine(
        isLoading,
        isRescanning,
        permissionDenied,
        permissionPermanentlyDenied,
    ) { loading, rescanning, denied, permanent ->
        Flags(loading, rescanning, denied, permanent)
    }
    private val selection = combine(selectedIds, isDeleting, showDeleteConfirmation) { ids, deleting, confirming ->
        SelectionState(ids, deleting, confirming)
    }

    val uiState: StateFlow<SongsUiState> =
        combine(observeSongs(), filters, flags, selection) { songs, filter, flag, select ->
            val (format, sort) = filter
            // Query first, then format: both are just predicates, but narrowing by the typed
            // term before the chip keeps the sort working over the smaller list.
            val matching = songs.matching(filter.query)
            val filtered = if (format == null) matching else matching.filter { it.format == format }
            val sorted = when (sort) {
                SongSortOrder.TITLE -> filtered.sortedBy { it.title.lowercase() }
                SongSortOrder.SIZE -> filtered.sortedByDescending { it.sizeBytes }
                // Newest first. Files whose timestamp could not be read carry 0 and so land at
                // the bottom rather than masquerading as the oldest additions.
                SongSortOrder.ADDED -> filtered.sortedByDescending { it.dateAddedEpochMs }
            }
            SongsUiState(
                songs = sorted,
                isLoading = flag.isLoading,
                isRescanning = flag.isRescanning,
                permissionDenied = flag.permissionDenied,
                permissionPermanentlyDenied = flag.permissionPermanentlyDenied,
                formatFilter = format,
                sortOrder = sort,
                isSearchOpen = filter.searchOpen,
                searchQuery = filter.query,
                // Narrowed to what is actually on screen. A track can leave the list under it
                // — deleted elsewhere, or filtered out by a format chip — and a selection
                // holding ids the user can no longer see would delete tracks they cannot
                // check, and would keep the selection bar open over an apparently empty
                // selection.
                selectedIds = select.ids intersect sorted.mapTo(mutableSetOf()) { it.id },
                isDeleting = select.isDeleting,
                showDeleteConfirmation = select.showConfirmation,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SongsUiState())

    private data class SelectionState(
        val ids: Set<String>,
        val isDeleting: Boolean,
        val showConfirmation: Boolean,
    )

    private data class Flags(
        val isLoading: Boolean,
        val isRescanning: Boolean,
        val permissionDenied: Boolean,
        val permissionPermanentlyDenied: Boolean,
    )

    private data class Filters(
        val format: AudioFormat?,
        val sort: SongSortOrder,
        val searchOpen: Boolean,
        val query: String,
    )

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            isLoading.value = true
            if (!ensureAudioAccess()) {
                isLoading.value = false
                return@launch
            }
            loadLibrary()
        }
    }

    fun onRescanClick() {
        viewModelScope.launch {
            // A rescan is the natural place to ask again: after the first denial the list
            // is empty, and this button is the only thing on screen promising a library.
            // Requesting here is what makes that promise hold — without it the scan runs
            // against a permission that is still refused and finds nothing.
            if (!ensureAudioAccess()) return@launch
            isRescanning.value = true
            scanLibrary()
            isRescanning.value = false
        }
    }

    /** Sends the user to Android's app settings, the only place a permanently denied
     *  permission can be turned back on. */
    fun onOpenSettingsClick() {
        permissionController.openAppSettings()
    }

    /**
     * Guarantees audio-library access, prompting for it when it is still unheld.
     *
     * Returns whether the library may be read, and mirrors the outcome into
     * [permissionDenied] / [permissionPermanentlyDenied] so the screen can explain an empty
     * list either way. Deliberately does not touch the loading flags: a denial must leave the
     * screen exactly as it found it, or a caller that bails out on the early return strands the
     * spinner on screen with no way to rescan.
     */
    private suspend fun ensureAudioAccess(): Boolean {
        if (permissionController.hasAudioLibraryAccess()) {
            permissionDenied.value = false
            permissionPermanentlyDenied.value = false
            return true
        }
        val granted = permissionController.requestAudioLibraryAccess() == PermissionStatus.Granted
        permissionDenied.value = !granted
        permissionPermanentlyDenied.value =
            !granted && permissionController.isAudioLibraryAccessPermanentlyDenied()
        return granted
    }

    fun onFormatFilterSelected(format: AudioFormat?) {
        formatFilter.value = format
    }

    /* ── Search ───────────────────────────────────────────────────────────── */

    fun onSearchOpen() {
        isSearchOpen.value = true
    }

    /**
     * Closes the field **and clears the term**.
     *
     * Keeping the query while hiding the field would leave the library silently filtered with
     * nothing on screen to say why — the worst kind of missing track.
     */
    fun onSearchClose() {
        isSearchOpen.value = false
        searchQuery.value = ""
    }

    fun onSearchQueryChanged(query: String) {
        searchQuery.value = query
    }

    /** The design exposes sorting as one cycling label rather than three separate controls. */
    fun onSortToggled() {
        val orders = SongSortOrder.entries
        sortOrder.value = orders[(orders.indexOf(sortOrder.value) + 1) % orders.size]
    }

    /**
     * Plays the whole visible list from the tapped track, rather than that track alone — or
     * toggles the row, once a selection is open.
     *
     * A tap changing meaning is the standard list-selection idiom, and the alternative is
     * worse: leaving tap as play during a selection means every row has a small checkbox as
     * its only selection target, and starting playback is a jarring thing to do by accident
     * while ticking rows.
     *
     * The queue is what next/previous move through, so enqueuing a single song leaves both
     * buttons dead and nothing to advance to when it ends. Handing over the *sorted and
     * filtered* list means the queue matches what is on screen — next goes to the row below
     * the one you tapped, whichever ordering is active.
     */
    fun onSongClick(song: Song) {
        if (uiState.value.isSelecting) {
            onSongToggled(song)
            return
        }
        val songs = uiState.value.songs
        val index = songs.indexOfFirst { it.id == song.id }
        if (index >= 0) playQueue(songs, index) else playQueue(listOf(song), 0)
    }

    /* ── Selection ────────────────────────────────────────────────────────── */

    /** Long press is what opens a selection; afterwards a plain tap is enough. */
    fun onSongToggled(song: Song) {
        selectedIds.update { current ->
            if (song.id in current) current - song.id else current + song.id
        }
    }

    /** Selects every *visible* track, so it respects an active format filter. */
    fun onSelectAllToggled() {
        val visible = uiState.value.songs.mapTo(mutableSetOf()) { it.id }
        selectedIds.value = if (uiState.value.allVisibleSelected) emptySet() else visible
    }

    fun onClearSelection() {
        selectedIds.value = emptySet()
    }

    fun onDeleteSelectedClick() {
        if (uiState.value.selectedIds.isNotEmpty()) showDeleteConfirmation.value = true
    }

    fun onDeleteDismissed() {
        showDeleteConfirmation.value = false
    }

    /**
     * Deletes the selection, then clears only what actually went.
     *
     * The survivors stay selected on purpose: below Android 11 a batch can partially fail, and
     * a user who declines the system consent dialog gets their selection back rather than
     * having to rebuild it.
     */
    fun onDeleteSelectedConfirmed() {
        val songs = uiState.value.selectedSongs
        if (songs.isEmpty() || isDeleting.value) return

        showDeleteConfirmation.value = false
        viewModelScope.launch {
            isDeleting.value = true
            try {
                val removed = deleteSongs(songs).mapTo(mutableSetOf()) { it.id }
                selectedIds.update { current -> current - removed }
            } finally {
                // In a finally so a throwing delete cannot strand the screen in a state where
                // the delete button is permanently inert.
                isDeleting.value = false
            }
        }
    }

    private suspend fun loadLibrary() {
        permissionDenied.value = false
        isLoading.value = true
        scanLibrary()
        isLoading.value = false
    }
}

/**
 * Tracks matching [query] across title, artist and album.
 *
 * Every whitespace-separated term has to match *something*, but not the same something — so
 * "kanye graduation" finds the track whose artist is one and album the other, which a single
 * `contains` over the joined string would only manage if the user happened to type the fields
 * in the order they are concatenated.
 *
 * Substring rather than prefix matching: people search for the word they remember, which is
 * as often in the middle of a title as at the start of it.
 */
private fun List<Song>.matching(query: String): List<Song> {
    val terms = query.trim().lowercase().split(' ').filter { it.isNotEmpty() }
    if (terms.isEmpty()) return this
    return filter { song ->
        val haystack = listOf(song.title, song.artist, song.album).map { it.lowercase() }
        terms.all { term -> haystack.any { it.contains(term) } }
    }
}
