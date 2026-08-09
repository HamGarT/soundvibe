package com.hamgar.soundvibe.domain.repository

import com.hamgar.soundvibe.domain.model.PlaybackSession

/** Storage for the last known playback position, so it survives the process. */
interface PlaybackSessionRepository {
    /** The stored session, or null if nothing has played yet. */
    suspend fun load(): PlaybackSession?

    suspend fun save(session: PlaybackSession)

    suspend fun clear()
}
