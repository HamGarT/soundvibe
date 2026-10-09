package com.hamgar.soundvibe.feature.onlinesearch

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hamgar.soundvibe.domain.model.OnlineSearchRow
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.usecase.discovery.ClearRecentSearchesUseCase
import com.hamgar.soundvibe.domain.usecase.discovery.ObserveRecentSearchesUseCase
import com.hamgar.soundvibe.domain.usecase.discovery.RecordSearchUseCase
import com.hamgar.soundvibe.domain.usecase.onlinemusic.SearchOnlineUseCase
import com.hamgar.soundvibe.domain.usecase.playback.AddToQueueUseCase
import com.hamgar.soundvibe.domain.usecase.playback.PlayNextUseCase
import com.hamgar.soundvibe.domain.usecase.playback.PlayQueueUseCase
import com.hamgar.soundvibe.domain.usecase.stats.ObserveRecentlyPlayedUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Typing *is* the search: there is no button, and each keystroke is a chance to fetch more.
 *
 * Which is why the whole search runs inside `collectLatest` — a new character cancels the
 * delay *and* any request already on the wire, so the results that land are always the ones
 * for the text still in the field. A slower earlier query coming back after a faster later
 * one would otherwise overwrite it, which is the classic way a search box shows answers to
 * questions nobody asked.
 *
 * Around the results, the view model also owns the discovery page shown before a query: the
 * recent searches and the recently played list, both observed from repositories so they stay
 * current. A query is remembered in recent searches when a result is *opened* — deemed useful
 * only once acted on — never while it is still being typed.
 *
 * Taps split in two, and the difference is navigation rather than work. A track row queues
 * what is already on screen, from the tapped row down, so next and previous have somewhere to
 * go. A collection or artist row has no songs on screen to queue — only a name and an id — so
 * it opens a page that fetches them: the screen hands that row to [OnlineSearchScreen]'s
 * `onOpenAlbum`/`onOpenArtist`, and the waiting, the empty list and the failure live on that
 * page rather than under the results, where they would replace a list the user can still use.
 */
class OnlineSearchViewModel(
    private val searchOnline: SearchOnlineUseCase,
    private val playQueue: PlayQueueUseCase,
    private val playNext: PlayNextUseCase,
    private val addToQueue: AddToQueueUseCase,
    observeRecentSearches: ObserveRecentSearchesUseCase,
    private val recordSearch: RecordSearchUseCase,
    private val clearRecentSearches: ClearRecentSearchesUseCase,
    observeRecentlyPlayed: ObserveRecentlyPlayedUseCase,
) : ViewModel() {

    private val query = MutableStateFlow("")
    private val results = MutableStateFlow<List<OnlineSearchRow>>(emptyList())
    private val filter = MutableStateFlow(SearchFilter.ALL)
    private val isSearching = MutableStateFlow(false)
    private val hasSearched = MutableStateFlow(false)
    private val hasError = MutableStateFlow(false)

    /** The search's own state, gathered first so the outer [combine] stays typed. */
    private val searchState = combine(
        query,
        results,
        isSearching,
        hasSearched,
        hasError,
    ) { query, results, searching, searched, error ->
        SearchState(query, results, searching, searched, error)
    }

    val uiState: StateFlow<OnlineSearchUiState> = combine(
        searchState,
        filter,
        observeRecentSearches(),
        observeRecentlyPlayed(RECENTLY_PLAYED_LIMIT),
    ) { search, filter, recents, recentlyPlayed ->
        OnlineSearchUiState(
            query = search.query,
            rows = search.results.filter { filter.matches(it.type) },
            filter = filter,
            hasAnyResults = search.results.isNotEmpty(),
            isSearching = search.isSearching,
            hasSearched = search.hasSearched,
            hasError = search.hasError,
            recentSearches = recents,
            recentlyPlayed = recentlyPlayed,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), OnlineSearchUiState())

    init {
        viewModelScope.launch {
            query.collectLatest { raw ->
                // The debounce, and it doubles as the throttle: while this delay is running
                // the next keystroke has already cancelled it. One line, no timer state.
                delay(DEBOUNCE_MS)

                val trimmed = raw.trim()
                if (trimmed.length < MIN_QUERY_LENGTH) {
                    results.value = emptyList()
                    isSearching.value = false
                    hasSearched.value = false
                    hasError.value = false
                    return@collectLatest
                }

                isSearching.value = true
                hasError.value = false
                try {
                    results.value = searchOnline(trimmed)
                    hasSearched.value = true
                    isSearching.value = false
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (_: Exception) {
                    // The network failing and the upstream refusing look the same from here,
                    // and the screen says the same honest thing about both.
                    results.value = emptyList()
                    hasSearched.value = true
                    hasError.value = true
                    isSearching.value = false
                }
            }
        }
    }

    fun onQueryChange(value: String) {
        query.value = value
    }

    fun onFilterChange(value: SearchFilter) {
        filter.value = value
    }

    /** A tap on a recent-search chip: put the query back in the field, which searches again. */
    fun onRecentSearch(query: String) {
        this.query.value = query
    }

    fun onClearRecentSearches() {
        viewModelScope.launch { clearRecentSearches() }
    }

    /**
     * A result is being opened — played or navigated to. That is the moment the query is worth
     * remembering; typing it was not.
     */
    fun onResultOpened() {
        val trimmed = uiState.value.query.trim()
        if (trimmed.length < MIN_QUERY_LENGTH) return
        viewModelScope.launch { recordSearch(trimmed) }
    }

    /**
     * A tap on a *track* row. Collection and artist rows never reach here — the screen routes
     * them to navigation, because the page they open owns their loading and failure states.
     */
    fun onRowClick(row: OnlineSearchRow) {
        if (row is OnlineSearchRow.Track) playFrom(row)
    }

    /** A tap on the "Recently played" carousel: plays the list from the tapped track onward. */
    fun onRecentlyPlayedClick(song: Song) {
        val songs = uiState.value.recentlyPlayed
        val index = songs.indexOfFirst { it.id == song.id }
        if (index >= 0) playQueue(songs, index) else playQueue(listOf(song), 0)
    }

    /** The sheet's "play next": slots the track right after the current one and starts it. */
    fun onPlayNext(song: Song) = playNext(song)

    /** The sheet's "add to queue": appends to the end without interrupting playback. */
    fun onAddToQueue(song: Song) = addToQueue(song)

    /**
     * Plays the *filtered* results from the tapped row down — a queue of tracks only, since
     * a collection sitting between two songs is not something the player can step through.
     */
    private fun playFrom(tapped: OnlineSearchRow.Track) {
        val tracks = uiState.value.rows
            .dropWhile { it.id != tapped.id }
            .filterIsInstance<OnlineSearchRow.Track>()
            .map { it.song }
        if (tracks.isNotEmpty()) playQueue(tracks, 0) else playQueue(listOf(tapped.song), 0)
    }

    /** What the search's flows hold while they are being folded into [OnlineSearchUiState]. */
    private data class SearchState(
        val query: String,
        val results: List<OnlineSearchRow>,
        val isSearching: Boolean,
        val hasSearched: Boolean,
        val hasError: Boolean,
    )

    private companion object {
        const val DEBOUNCE_MS = 400L
        const val MIN_QUERY_LENGTH = 2
        const val RECENTLY_PLAYED_LIMIT = 12
    }
}
