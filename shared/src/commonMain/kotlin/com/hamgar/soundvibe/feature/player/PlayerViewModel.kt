package com.hamgar.soundvibe.feature.player

import androidx.lifecycle.ViewModel
import com.hamgar.soundvibe.domain.model.PlaybackState
import com.hamgar.soundvibe.domain.usecase.playback.ObservePlaybackStateUseCase
import com.hamgar.soundvibe.domain.usecase.playback.SeekToUseCase
import com.hamgar.soundvibe.domain.usecase.playback.TogglePlayPauseUseCase
import kotlinx.coroutines.flow.StateFlow

class PlayerViewModel(
    observePlaybackState: ObservePlaybackStateUseCase,
    private val togglePlayPause: TogglePlayPauseUseCase,
    private val seekTo: SeekToUseCase,
) : ViewModel() {

    val playbackState: StateFlow<PlaybackState> = observePlaybackState()

    fun onTogglePlayPause() = togglePlayPause()
    fun onSeekTo(positionMs: Long) = seekTo(positionMs)
}
