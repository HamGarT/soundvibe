package com.hamgar.soundvibe.domain.repository

import com.hamgar.soundvibe.domain.model.ListeningStatsSummary
import com.hamgar.soundvibe.domain.model.StatsPeriod
import kotlinx.coroutines.flow.Flow

interface ListeningStatsRepository {
    fun observeStats(period: StatsPeriod): Flow<ListeningStatsSummary>

    /** Called on every completed/started play so rankings can update. */
    suspend fun recordPlay(songId: String, playedAtEpochMs: Long)
}
