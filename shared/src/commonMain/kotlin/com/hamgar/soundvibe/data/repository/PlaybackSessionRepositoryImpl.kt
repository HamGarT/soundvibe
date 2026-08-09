package com.hamgar.soundvibe.data.repository

import com.hamgar.soundvibe.data.local.database.PlaybackSessionQueries
import com.hamgar.soundvibe.domain.model.PlaybackSession
import com.hamgar.soundvibe.domain.model.RepeatMode
import com.hamgar.soundvibe.domain.repository.PlaybackSessionRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The queue is stored as one delimited string, joined on the ASCII unit separator (31). No
 * song id can contain it — MediaStore ids are numeric on Android, file paths on iOS — so the
 * list round-trips without escaping.
 *
 * Built from its code point rather than written as a literal: the character is invisible, and
 * a separator you cannot see in the source is one a later edit can silently delete.
 */
private val IdSeparator = Char(31).toString()

class PlaybackSessionRepositoryImpl(
    private val queries: PlaybackSessionQueries,
) : PlaybackSessionRepository {

    override suspend fun load(): PlaybackSession? = withContext(Dispatchers.Default) {
        val row = queries.select().executeAsOneOrNull() ?: return@withContext null
        val ids = row.songIds.split(IdSeparator).filter { it.isNotEmpty() }
        if (ids.isEmpty()) return@withContext null

        PlaybackSession(
            songIds = ids,
            currentIndex = row.currentIndex.toInt().coerceIn(ids.indices),
            positionMs = row.positionMs.coerceAtLeast(0L),
            shuffle = row.shuffle != 0L,
            // A repeat mode written by a newer build, or one since removed, falls back to OFF
            // rather than failing the whole restore.
            repeatMode = RepeatMode.entries.firstOrNull { it.name == row.repeatMode } ?: RepeatMode.OFF,
        )
    }

    override suspend fun save(session: PlaybackSession): Unit = withContext(Dispatchers.Default) {
        queries.upsert(
            songIds = session.songIds.joinToString(IdSeparator),
            currentIndex = session.currentIndex.toLong(),
            positionMs = session.positionMs,
            shuffle = if (session.shuffle) 1L else 0L,
            repeatMode = session.repeatMode.name,
        )
    }

    override suspend fun clear(): Unit = withContext(Dispatchers.Default) {
        queries.clear()
    }
}
