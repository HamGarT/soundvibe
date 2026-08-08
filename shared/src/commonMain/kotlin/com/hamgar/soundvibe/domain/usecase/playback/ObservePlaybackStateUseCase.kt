package com.hamgar.soundvibe.domain.usecase.playback

import com.hamgar.soundvibe.domain.model.PlaybackState
import com.hamgar.soundvibe.domain.repository.PlaybackRepository
import kotlinx.coroutines.flow.StateFlow

class ObservePlaybackStateUseCase(private val repository: PlaybackRepository) {
    operator fun invoke(): StateFlow<PlaybackState> = repository.playbackState
}
