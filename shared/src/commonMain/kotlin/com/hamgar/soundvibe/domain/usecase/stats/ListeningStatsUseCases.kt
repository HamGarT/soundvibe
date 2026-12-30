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

/** Observes the most recent tracks as listening history changes. */
class ObserveRecentlyPlayedUseCase(private val repository: ListeningStatsRepository) {
    operator fun invoke(limit: Int = 12): Flow<List<Song>> = repository.observeRecentlyPlayed(limit)
}

/** The "ALL TIME" figure on the Play time card. See the repository for why it is its own read. */
class ObserveAllTimeListeningUseCase(private val repository: ListeningStatsRepository) {
    operator fun invoke(): Flow<Long> = repository.observeAllTimeListeningMs()
}
