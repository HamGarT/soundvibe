package com.hamgar.soundvibe.feature.topsongs

import com.hamgar.soundvibe.domain.model.ListeningStatsSummary
import com.hamgar.soundvibe.domain.model.StatsPeriod

data class TopSongsUiState(
    val period: StatsPeriod = StatsPeriod.DAILY,
    val summary: ListeningStatsSummary = ListeningStatsSummary(
        period = StatsPeriod.DAILY,
        totalPlays = 0,
        totalListeningMs = 0L,
        ranked = emptyList(),
    ),
)
