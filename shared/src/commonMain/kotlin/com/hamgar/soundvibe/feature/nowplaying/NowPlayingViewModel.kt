package com.hamgar.soundvibe.feature.nowplaying

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hamgar.soundvibe.core.navigation.NowPlayingTab
import com.hamgar.soundvibe.domain.model.RepeatMode
import com.hamgar.soundvibe.domain.usecase.playback.ObservePlaybackStateUseCase
import com.hamgar.soundvibe.domain.usecase.playback.ObserveQueueUseCase
import com.hamgar.soundvibe.domain.usecase.playback.SeekToUseCase
import com.hamgar.soundvibe.domain.usecase.playback.SetRepeatModeUseCase
import com.hamgar.soundvibe.domain.usecase.playback.SetShuffleUseCase
import com.hamgar.soundvibe.domain.usecase.playback.SkipNextUseCase
import com.hamgar.soundvibe.domain.usecase.playback.SkipPreviousUseCase
import com.hamgar.soundvibe.domain.usecase.playback.SkipToIndexUseCase
import com.hamgar.soundvibe.domain.usecase.playback.TogglePlayPauseUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/**
 * Owns the turntable screen's transport state — playback + queue, shared by all three
 * tabs (Song, Library, Lyrics) and the queue sheet. The mini player bar uses the
 * lighter-weight [com.hamgar.soundvibe.feature.player.PlayerViewModel] instead, since it
 * only ever needs play/pause.
 */
class NowPlayingViewModel(
    observePlaybackState: ObservePlaybackStateUseCase,
    observeQueue: ObserveQueueUseCase,
    private val togglePlayPause: TogglePlayPauseUseCase,
    private val seekTo: SeekToUseCase,
    private val skipNext: SkipNextUseCase,
    private val skipPrevious: SkipPreviousUseCase,
    private val skipToIndex: SkipToIndexUseCase,
    private val setShuffle: SetShuffleUseCase,
    private val setRepeatMode: SetRepeatModeUseCase,
) : ViewModel() {

    private val selectedTab = MutableStateFlow(NowPlayingTab.SONG)
    private val isQueueSheetVisible = MutableStateFlow(false)

    val uiState: StateFlow<NowPlayingUiState> = combine(
        observePlaybackState(),
        observeQueue(),
        selectedTab,
        isQueueSheetVisible,
    ) { playback, queue, tab, queueVisible ->
        NowPlayingUiState(playback = playback, queue = queue, selectedTab = tab, isQueueSheetVisible = queueVisible)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NowPlayingUiState())

    fun onTabSelected(tab: NowPlayingTab) {
        selectedTab.value = tab
    }

    fun onTogglePlayPause() = togglePlayPause()
    fun onSeekTo(positionMs: Long) = seekTo(positionMs)
    fun onSkipNext() = skipNext()
    fun onSkipPrevious() = skipPrevious()

    fun onShuffleToggled() {
        setShuffle(!uiState.value.queue.shuffle)
    }

    fun onRepeatModeCycled() {
        val next = when (uiState.value.queue.repeatMode) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
        setRepeatMode(next)
    }

    fun onQueueClick() {
        isQueueSheetVisible.value = true
    }

    fun onQueueDismiss() {
        isQueueSheetVisible.value = false
    }

    fun onQueueItemSelected(index: Int) {
        skipToIndex(index)
        isQueueSheetVisible.value = false
    }
}
