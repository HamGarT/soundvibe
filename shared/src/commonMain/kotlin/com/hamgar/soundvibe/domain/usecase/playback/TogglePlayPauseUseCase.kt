package com.hamgar.soundvibe.domain.usecase.playback

import com.hamgar.soundvibe.domain.repository.PlaybackRepository

class TogglePlayPauseUseCase(private val repository: PlaybackRepository) {
    operator fun invoke() = repository.togglePlayPause()
}
