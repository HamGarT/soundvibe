package com.hamgar.soundvibe.domain.repository

import kotlinx.coroutines.flow.Flow

/**
 * The queries the user has actually acted on, newest first.
 *
 * Distinct from play history: a search that was never opened is not remembered, so tapping a
 * result is what promotes a query into this list. Short, one-line strings, deduplicated
 * case-insensitively and capped, which is all a "recent searches" strip needs.
 */
interface SearchHistoryRepository {

    /** Emits the current list immediately, then again whenever it changes. */
    fun observeRecentSearches(): Flow<List<String>>

    /** Records [query] at the top, dropping any earlier case-insensitive duplicate. */
    suspend fun record(query: String)

    /** Empties the list. */
    suspend fun clear()
}
