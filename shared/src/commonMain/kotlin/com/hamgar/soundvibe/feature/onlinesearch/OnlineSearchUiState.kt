package com.hamgar.soundvibe.feature.onlinesearch

import com.hamgar.soundvibe.domain.model.Song

/**
 * What the online search screen is showing.
 *
 * [hasSearched] is separate from [results] being empty on purpose: "nothing found" and
 * "nothing asked yet" are different sentences to put in front of someone, and a single empty
 * list cannot tell them apart. [isSearching] outranks both while it is true — the screen
 * shows a spinner and remembers nothing about the previous answer.
 */
data class OnlineSearchUiState(
    val query: String = "",
    val results: List<Song> = emptyList(),
    val isSearching: Boolean = false,
    val hasSearched: Boolean = false,
    val hasError: Boolean = false,
)
