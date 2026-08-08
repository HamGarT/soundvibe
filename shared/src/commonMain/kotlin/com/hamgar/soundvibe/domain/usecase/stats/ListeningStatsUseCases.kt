package com.hamgar.soundvibe.domain.usecase.stats

import com.hamgar.soundvibe.domain.model.ListeningStatsSummary
import com.hamgar.soundvibe.domain.model.StatsPeriod
import com.hamgar.soundvibe.domain.repository.ListeningStatsRepository
import kotlinx.coroutines.flow.Flow

class ObserveListeningStatsUseCase(private val repository: ListeningStatsRepository) {
    operator fun invoke(period: StatsPeriod): Flow<ListeningStatsSummary> =
        repository.observeStats(period)
}

class RecordPlayUseCase(private val repository: ListeningStatsRepository) {
    suspend operator fun invoke(songId: String, playedAtEpochMs: Long) =
        repository.recordPlay(songId, playedAtEpochMs)
}
