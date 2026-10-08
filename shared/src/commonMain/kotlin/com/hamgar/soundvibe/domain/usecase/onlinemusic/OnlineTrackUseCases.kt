package com.hamgar.soundvibe.domain.usecase.onlinemusic

import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.repository.OnlineTrackRepository
import kotlinx.coroutines.flow.StateFlow

/** The internet tracks this install has kept, as [Song]s. */
class ObserveOnlineTracksUseCase(private val repository: OnlineTrackRepository) {
    operator fun invoke(): StateFlow<List<Song>> = repository.tracks
}

/** Keeps an online track's snapshot, so it survives the screen that found it. */
class SaveOnlineTrackUseCase(private val repository: OnlineTrackRepository) {
    suspend operator fun invoke(song: Song) = repository.save(song)
}
