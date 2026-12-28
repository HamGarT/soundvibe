package com.hamgar.soundvibe.domain.usecase.playback

import com.hamgar.soundvibe.domain.model.PlaybackState
import com.hamgar.soundvibe.domain.repository.PlaybackRepository
import kotlinx.coroutines.flow.StateFlow

class ObservePlaybackStateUseCase(private val repository: PlaybackRepository) {
    //word operator tells Kotlin:
    //"This function has a special meaning when used with a particular symbol/syntax."
    operator fun invoke(): StateFlow<PlaybackState> = repository.playbackState

    fun startedAtEpochMs(songId: String): Long? = repository.startedAtEpochMs(songId)
}
