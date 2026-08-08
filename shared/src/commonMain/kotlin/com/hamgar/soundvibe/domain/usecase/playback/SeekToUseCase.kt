package com.hamgar.soundvibe.domain.usecase.playback

import com.hamgar.soundvibe.domain.repository.PlaybackRepository

class SeekToUseCase(private val repository: PlaybackRepository) {
    operator fun invoke(positionMs: Long) = repository.seekTo(positionMs)
}
