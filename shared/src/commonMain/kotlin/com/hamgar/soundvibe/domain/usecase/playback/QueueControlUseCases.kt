package com.hamgar.soundvibe.domain.usecase.playback

import com.hamgar.soundvibe.domain.model.PlaybackSpeed
import com.hamgar.soundvibe.domain.model.Queue
import com.hamgar.soundvibe.domain.model.RepeatMode
import com.hamgar.soundvibe.domain.repository.PlaybackRepository
import kotlinx.coroutines.flow.StateFlow

class ObserveQueueUseCase(private val repository: PlaybackRepository) {
    operator fun invoke(): StateFlow<Queue> = repository.queue
}

class SkipNextUseCase(private val repository: PlaybackRepository) {
    operator fun invoke(recordSkip: Boolean = true) = repository.skipNext(recordSkip)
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

/** Sets the playback rate. Session state, not a stored preference — see [PlaybackSpeed]. */
class SetPlaybackSpeedUseCase(private val repository: PlaybackRepository) {
    operator fun invoke(speed: PlaybackSpeed) = repository.setSpeed(speed)
}

/** Ends playback and clears the current track — used when the file behind it is going away. */
class StopPlaybackUseCase(private val repository: PlaybackRepository) {
    operator fun invoke() = repository.stop()
}
