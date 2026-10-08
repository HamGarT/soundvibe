package com.hamgar.soundvibe.feature.onlinesearch

import com.hamgar.soundvibe.domain.model.OnlineSearchRow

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
)
