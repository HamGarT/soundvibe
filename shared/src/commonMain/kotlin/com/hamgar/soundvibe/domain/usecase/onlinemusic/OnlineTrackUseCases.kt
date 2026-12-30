package com.hamgar.soundvibe.domain.usecase.onlinemusic

import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.repository.OnlineTrackRepository
import kotlinx.coroutines.flow.StateFlow

/** The internet tracks this install has kept, as [Song]s. */
class ObserveOnlineTracksUseCase(private val repository: OnlineTrackRepository) {
    operator fun invoke(): StateFlow<List<Song>> = repository.tracks
}
