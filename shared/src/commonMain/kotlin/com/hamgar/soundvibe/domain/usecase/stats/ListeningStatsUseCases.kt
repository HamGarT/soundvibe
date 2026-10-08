package com.hamgar.soundvibe.domain.usecase.stats

import com.hamgar.soundvibe.domain.model.ListeningStatsSummary
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.model.StatsPeriod
import com.hamgar.soundvibe.domain.repository.ListeningStatsRepository
import kotlinx.coroutines.flow.Flow

class ObserveListeningStatsUseCase(private val repository: ListeningStatsRepository) {
    operator fun invoke(period: StatsPeriod): Flow<ListeningStatsSummary> =
        repository.observeStats(period)
}

/**
 * The Home "Recently played" carousel. [limit] defaults to the twelve tracks the carousel
 * pages over, three at a time; the list re-sorts itself as tracks are played, so it needs no
 * separate refresh.
 */
class ObserveRecentlyPlayedUseCase(private val repository: ListeningStatsRepository) {
    operator fun invoke(limit: Int = 12): Flow<List<Song>> = repository.observeRecentlyPlayed(limit)
}

/** The "ALL TIME" figure on the Play time card. See the repository for why it is its own read. */
class ObserveAllTimeListeningUseCase(private val repository: ListeningStatsRepository) {
    operator fun invoke(): Flow<Long> = repository.observeAllTimeListeningMs()
}

class RecordPlayUseCase(private val repository: ListeningStatsRepository) {
    suspend operator fun invoke(song: Song, playedAtEpochMs: Long) =
        repository.recordPlay(song, playedAtEpochMs)
}
