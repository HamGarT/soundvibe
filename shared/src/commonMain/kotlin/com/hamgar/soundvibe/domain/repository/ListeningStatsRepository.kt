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

    /**
     * Total listening time since the app was installed, in millis.
     *
     * Separate from [observeStats] because no [StatsPeriod] covers all time, and because the
     * play log is pruned to 90 days — this is the one figure that has to be accumulated as
     * plays happen rather than derived from the log afterwards.
     */
    fun observeAllTimeListeningMs(): Flow<Long>

    /**
     * Called on every completed/started play so rankings can update.
     *
     * Takes the whole [Song] rather than an id because an online track's only copy lives on
     * the screen that found it: the repository has to snap it before the screen closes, or
     * the play would be counted in the totals and then vanish from every ranked list.
     */
    suspend fun recordPlay(song: Song, playedAtEpochMs: Long)
}
