package com.hamgar.soundvibe.feature.topsongs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.model.StatsPeriod
import com.hamgar.soundvibe.domain.usecase.playback.PlayQueueUseCase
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
    private val playQueue: PlayQueueUseCase,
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

    /** Plays the ranking from the tapped track down, so next and previous have a queue. */
    fun onSongClick(song: Song) {
        val songs = uiState.value.summary.ranked.map { it.song }
        val index = songs.indexOfFirst { it.id == song.id }
        if (index >= 0) playQueue(songs, index) else playQueue(listOf(song), 0)
    }
}
