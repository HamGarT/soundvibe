package com.hamgar.soundvibe.domain.usecase.playback

import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.repository.PlaybackRepository

class PlayQueueUseCase(private val repository: PlaybackRepository) {
    operator fun invoke(songs: List<Song>, startIndex: Int = 0) =
        repository.playQueue(songs, startIndex)
}
