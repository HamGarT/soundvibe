package com.hamgar.soundvibe.data.repository

import com.hamgar.soundvibe.data.local.database.PreferenceQueries
import com.hamgar.soundvibe.domain.repository.SearchHistoryRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

/**
 * Recent searches, kept in the existing preference table.
 *
 * A second use of the key/value store rather than a table of its own: the list is a handful of
 * short strings that is written and read whole, which is exactly what [PreferenceQueries] is
 * for, and reusing it costs no schema migration. The rows are namespaced under [KEY], so a
 * future preference can never collide with them.
 *
 * Read once, synchronously, exactly as [SettingsRepositoryImpl] reads its own: the list is a
 * couple of rows from a local file, and holding it in memory lets the strip render on the first
 * frame instead of popping in.
 */
class SearchHistoryRepositoryImpl(
    private val queries: PreferenceQueries,
) : SearchHistoryRepository {

    private val recent = MutableStateFlow(load())

    override fun observeRecentSearches(): Flow<List<String>> = recent.asStateFlow()

    override suspend fun record(query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        recent.update { current ->
            (listOf(trimmed) + current.filterNot { it.equals(trimmed, ignoreCase = true) })
                .take(MAX_RECENT)
        }
        persist()
    }

    override suspend fun clear() {
        recent.value = emptyList()
        withContext(Dispatchers.Default) { queries.delete(KEY) }
    }

    private fun load(): List<String> =
        queries.selectAll()
            .executeAsList()
            .firstOrNull { it.key == KEY }
            ?.value_
            ?.split(SEPARATOR)
            ?.filter { it.isNotBlank() }
            .orEmpty()

    private suspend fun persist() = withContext(Dispatchers.Default) {
        val encoded = recent.value.joinToString(SEPARATOR)
        if (encoded.isEmpty()) queries.delete(KEY) else queries.upsert(KEY, encoded)
    }

    private companion object {
        const val KEY = "recent_searches"

        /** Queries are single-line, so a newline is a safe delimiter and never appears in one. */
        const val SEPARATOR = "\n"

        const val MAX_RECENT = 12
    }
}
