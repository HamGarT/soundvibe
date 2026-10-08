package com.hamgar.soundvibe.domain.usecase.playback

import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.repository.PlaybackRepository

/** Appends the track to the end of the queue, leaving playback undisturbed. */
class AddToQueueUseCase(private val repository: PlaybackRepository) {
    operator fun invoke(song: Song) = repository.addToQueue(song)
}