package com.hamgar.soundvibe.domain.usecase.discovery

import com.hamgar.soundvibe.domain.repository.SearchHistoryRepository
import kotlinx.coroutines.flow.Flow

/** The "Recent searches" strip on the search screen. */
class ObserveRecentSearchesUseCase(private val repository: SearchHistoryRepository) {
    operator fun invoke(): Flow<List<String>> = repository.observeRecentSearches()
}

/**
 * Remembers a query the user acted on. The trim lives here so `" daft punk "` and
 * `"daft punk"` are one entry everywhere, the same rule the online search applies.
 */
class RecordSearchUseCase(private val repository: SearchHistoryRepository) {
    suspend operator fun invoke(query: String) = repository.record(query.trim())
}

/** The "Clear" action on the "Recent searches" strip. */
class ClearRecentSearchesUseCase(private val repository: SearchHistoryRepository) {
    suspend operator fun invoke() = repository.clear()
}
