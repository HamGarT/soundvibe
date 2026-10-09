package com.hamgar.soundvibe.feature.onlinesearch

import com.hamgar.soundvibe.domain.model.OnlineSearchRow
import com.hamgar.soundvibe.domain.model.Song

/**
 * What the online search screen is showing.
 *
 * [rows] is what survives the current [filter], while [hasAnyResults] remembers whether the
 * unfiltered answer had anything at all — the two empty lists are different sentences to put
 * in front of someone: "no albums here" points at the chip row, "nothing matches" at the
 * query. [hasSearched] keeps "nothing asked yet" apart from both, and [isSearching] outranks
 * everything while it is true — the screen shows a spinner and remembers nothing about the
 * previous answer.
 *
 * Before anything is asked, the screen is a discovery page rather than a blank field, which
 * is what [recentSearches] and [recentlyPlayed] feed: the queries the user acted on and the
 * tracks they last played. Both are observed continuously, so a search made or a track played
 * anywhere is reflected the moment this page is next seen.
 *
 * A tap on a collection or artist row is not represented here at all: it navigates to a page
 * that carries its own loading, empty and failure states, so the results stay on screen and
 * a slow fetch never trades a usable list for a dead end.
 */
data class OnlineSearchUiState(
    val query: String = "",
    val rows: List<OnlineSearchRow> = emptyList(),
    val filter: SearchFilter = SearchFilter.ALL,
    val hasAnyResults: Boolean = false,
    val isSearching: Boolean = false,
    val hasSearched: Boolean = false,
    val hasError: Boolean = false,
    val recentSearches: List<String> = emptyList(),
    val recentlyPlayed: List<Song> = emptyList(),
) {
    /** True when the discovery page should stand in for results: nothing asked, nothing running. */
    val showDiscovery: Boolean
        get() = !isSearching && !hasError && query.trim().length < MIN_QUERY_LENGTH

    private companion object {
        const val MIN_QUERY_LENGTH = 2
    }
}
