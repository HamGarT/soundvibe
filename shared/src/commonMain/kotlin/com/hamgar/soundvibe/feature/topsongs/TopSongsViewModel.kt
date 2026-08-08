package com.hamgar.soundvibe.feature.topsongs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hamgar.soundvibe.core.common.currentTimeMillis
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.model.StatsPeriod
import com.hamgar.soundvibe.domain.usecase.playback.PlaySongUseCase
import com.hamgar.soundvibe.domain.usecase.stats.ObserveListeningStatsUseCase
import com.hamgar.soundvibe.domain.usecase.stats.RecordPlayUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TopSongsViewModel(
    private val observeListeningStats: ObserveListeningStatsUseCase,
    private val playSong: PlaySongUseCase,
    private val recordPlay: RecordPlayUseCase,
) : ViewModel() {

    private val period = MutableStateFlow(StatsPeriod.DAILY)
    private val summary = MutableStateFlow(TopSongsUiState().summary)

    /** Cancelled and replaced on every period change — otherwise each switch would leave a
     *  collector running and later periods would fight over [summary]. */
    private var statsJob: Job? = null

    val uiState: StateFlow<TopSongsUiState> = combine(period, summary) { p, s ->
        TopSongsUiState(period = p, summary = s)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TopSongsUiState())

    init {
        onPeriodSelected(StatsPeriod.DAILY)
    }

    fun onPeriodSelected(newPeriod: StatsPeriod) {
        period.value = newPeriod
        statsJob?.cancel()
        statsJob = viewModelScope.launch {
            observeListeningStats(newPeriod).collect { summary.value = it }
        }
    }

    fun onSongClick(song: Song) {
        playSong(song)
        viewModelScope.launch { recordPlay(song.id, currentTimeMillis()) }
    }
}
