package com.hamgar.soundvibe.domain.usecase.playback

import com.hamgar.soundvibe.domain.model.Queue
import com.hamgar.soundvibe.domain.model.RepeatMode
import com.hamgar.soundvibe.domain.repository.PlaybackRepository
import kotlinx.coroutines.flow.StateFlow

class ObserveQueueUseCase(private val repository: PlaybackRepository) {
    operator fun invoke(): StateFlow<Queue> = repository.queue
}

class SkipNextUseCase(private val repository: PlaybackRepository) {
    operator fun invoke() = repository.skipNext()
}

class SkipPreviousUseCase(private val repository: PlaybackRepository) {
    operator fun invoke() = repository.skipPrevious()
}

class SkipToIndexUseCase(private val repository: PlaybackRepository) {
    operator fun invoke(index: Int) = repository.skipToIndex(index)
}

class SetShuffleUseCase(private val repository: PlaybackRepository) {
    operator fun invoke(enabled: Boolean) = repository.setShuffle(enabled)
}

class SetRepeatModeUseCase(private val repository: PlaybackRepository) {
    operator fun invoke(mode: RepeatMode) = repository.setRepeatMode(mode)
}
