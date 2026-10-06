package com.hamgar.soundvibe.feature.onlinesearch

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.usecase.onlinemusic.SearchOnlineUseCase
import com.hamgar.soundvibe.domain.usecase.playback.PlayQueueUseCase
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
 */
class OnlineSearchViewModel(
    private val searchOnline: SearchOnlineUseCase,
    private val playQueue: PlayQueueUseCase,
) : ViewModel() {

    private val query = MutableStateFlow("")
    private val results = MutableStateFlow<List<Song>>(emptyList())
    private val isSearching = MutableStateFlow(false)
    private val hasSearched = MutableStateFlow(false)
    private val hasError = MutableStateFlow(false)

    val uiState: StateFlow<OnlineSearchUiState> = combine(
        query,
        results,
        isSearching,
        hasSearched,
        hasError,
    ) { query, results, searching, searched, error ->
        OnlineSearchUiState(
            query = query,
            results = results,
            isSearching = searching,
            hasSearched = searched,
            hasError = error,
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

    /** Plays the results from the tapped row down, so next and previous have somewhere to go. */
    fun onSongClick(song: Song) {
        val songs = results.value
        val index = songs.indexOfFirst { it.id == song.id }
        if (index >= 0) playQueue(songs, index) else playQueue(listOf(song), 0)
    }

    private companion object {
        const val DEBOUNCE_MS = 400L
        const val MIN_QUERY_LENGTH = 2
    }
}
