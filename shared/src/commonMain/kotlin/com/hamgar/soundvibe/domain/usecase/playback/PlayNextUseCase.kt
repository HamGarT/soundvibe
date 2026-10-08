package com.hamgar.soundvibe.domain.usecase.playback

import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.repository.PlaybackRepository

/** Puts the track immediately after the current one and starts it. */
class PlayNextUseCase(private val repository: PlaybackRepository) {
    operator fun invoke(song: Song) = repository.playNext(song)
}