package com.hamgar.soundvibe.feature.nowplaying

import com.hamgar.soundvibe.core.navigation.NowPlayingTab
import com.hamgar.soundvibe.domain.model.AudioFormat
import com.hamgar.soundvibe.domain.model.PlaybackState
import com.hamgar.soundvibe.domain.model.Queue
import com.hamgar.soundvibe.domain.model.SleepTimer

data class NowPlayingUiState(
    val playback: PlaybackState = PlaybackState.Idle,
    val queue: Queue = Queue.Empty,
    val selectedTab: NowPlayingTab = NowPlayingTab.SONG,
    val isQueueSheetVisible: Boolean = false,
    val isMoreSheetVisible: Boolean = false,
    val sleepTimer: SleepTimer = SleepTimer.OFF,
    /** From [com.hamgar.soundvibe.domain.model.AppSettings] — the two preferences this
     *  screen honours. */
    val spinRecord: Boolean = true,
    val showUtilityRow: Boolean = true,
) {
    val isHiRes: Boolean
        get() = playback.currentSong?.format.let { it == AudioFormat.FLAC || it == AudioFormat.WAV }
}
