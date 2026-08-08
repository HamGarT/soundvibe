package com.hamgar.soundvibe.feature.nowplaying

import com.hamgar.soundvibe.core.navigation.NowPlayingTab
import com.hamgar.soundvibe.domain.model.AudioFormat
import com.hamgar.soundvibe.domain.model.PlaybackState
import com.hamgar.soundvibe.domain.model.Queue

data class NowPlayingUiState(
    val playback: PlaybackState = PlaybackState.Idle,
    val queue: Queue = Queue.Empty,
    val selectedTab: NowPlayingTab = NowPlayingTab.SONG,
    val isQueueSheetVisible: Boolean = false,
) {
    val isHiRes: Boolean
        get() = playback.currentSong?.format.let { it == AudioFormat.FLAC || it == AudioFormat.WAV }
}
