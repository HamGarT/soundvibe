package com.hamgar.soundvibe.domain.repository

import com.hamgar.soundvibe.domain.model.ListeningStatsSummary
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.model.StatsPeriod
import kotlinx.coroutines.flow.Flow

interface ListeningStatsRepository {
    fun observeStats(period: StatsPeriod): Flow<ListeningStatsSummary>

    /**
     * The last [limit] *distinct* tracks played, most recent first.
     *
     * Distinct because a track played three times in a row is one thing you listened to, not
     * three — a raw event list would fill the section with the same row repeated.
     */
    fun observeRecentlyPlayed(limit: Int): Flow<List<Song>>

    /** Called on every completed/started play so rankings can update. */
    suspend fun recordPlay(songId: String, playedAtEpochMs: Long)
}
