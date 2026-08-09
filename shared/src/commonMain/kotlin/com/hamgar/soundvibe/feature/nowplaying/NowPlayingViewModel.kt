package com.hamgar.soundvibe.feature.nowplaying

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hamgar.soundvibe.core.navigation.NowPlayingTab
import com.hamgar.soundvibe.domain.model.RepeatMode
import com.hamgar.soundvibe.domain.model.SleepTimer
import com.hamgar.soundvibe.domain.usecase.settings.UpdateSettingsUseCase
import com.hamgar.soundvibe.domain.usecase.library.DeleteSongUseCase
import com.hamgar.soundvibe.domain.usecase.playback.StopPlaybackUseCase
import com.hamgar.soundvibe.domain.usecase.settings.ObserveSettingsUseCase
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
import kotlinx.coroutines.launch

/**
 * Owns the turntable screen's transport state — playback + queue, shared by all three
 * tabs (Song, Library, Lyrics) and the queue sheet. The mini player bar uses the
 * lighter-weight [com.hamgar.soundvibe.feature.player.PlayerViewModel] instead, since it
 * only ever needs play/pause.
 */
class NowPlayingViewModel(
    observePlaybackState: ObservePlaybackStateUseCase,
    observeQueue: ObserveQueueUseCase,
    observeSettings: ObserveSettingsUseCase,
    private val togglePlayPause: TogglePlayPauseUseCase,
    private val seekTo: SeekToUseCase,
    private val skipNext: SkipNextUseCase,
    private val skipPrevious: SkipPreviousUseCase,
    private val skipToIndex: SkipToIndexUseCase,
    private val setShuffle: SetShuffleUseCase,
    private val setRepeatMode: SetRepeatModeUseCase,
    private val updateSettings: UpdateSettingsUseCase,
    private val deleteSong: DeleteSongUseCase,
    private val stopPlayback: StopPlaybackUseCase,
) : ViewModel() {

    private val selectedTab = MutableStateFlow(NowPlayingTab.SONG)
    private val isQueueSheetVisible = MutableStateFlow(false)
    private val isMoreSheetVisible = MutableStateFlow(false)

    private val sheets = combine(isQueueSheetVisible, isMoreSheetVisible, ::Pair)

    val uiState: StateFlow<NowPlayingUiState> = combine(
        observePlaybackState(),
        observeQueue(),
        selectedTab,
        sheets,
        observeSettings(),
    ) { playback, queue, tab, (queueVisible, moreVisible), settings ->
        NowPlayingUiState(
            playback = playback,
            queue = queue,
            selectedTab = tab,
            isQueueSheetVisible = queueVisible,
            isMoreSheetVisible = moreVisible,
            sleepTimer = settings.sleepTimer,
            spinRecord = settings.spinRecord,
            showUtilityRow = settings.showUtilityRow,
        )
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

    fun onMoreClick() {
        isMoreSheetVisible.value = true
    }

    fun onMoreDismiss() {
        isMoreSheetVisible.value = false
    }

    /**
     * Deletes the playing track's file, having already been confirmed in the sheet.
     *
     * Playback moves off it *before* the file goes, so the player is never left holding a
     * handle to something that no longer exists. Skipping forward is the gentler option and
     * only falls back to stopping when the queue has nowhere to go — deleting one track from a
     * queue should not end the listening session.
     *
     * The sheet closes only on success: on Android the delete raises a system consent dialog,
     * and if that is declined nothing has happened and the sheet should still be there.
     */
    fun onDeleteTrack() {
        val song = uiState.value.playback.currentSong ?: return
        viewModelScope.launch {
            if (uiState.value.queue.hasNext) skipNext() else stopPlayback()
            if (deleteSong(song)) {
                isMoreSheetVisible.value = false
            }
        }
    }

    /**
     * Steps the sleep timer to the next preset and wraps.
     *
     * The design gives this row a single tap target and a value on the right rather than a
     * picker, so cycling is the only interaction it can express. The full list stays available
     * in Settings.
     */
    fun onSleepTimerCycled() {
        updateSettings { current ->
            val options = SleepTimer.entries
            current.copy(sleepTimer = options[(options.indexOf(current.sleepTimer) + 1) % options.size])
        }
    }
}
