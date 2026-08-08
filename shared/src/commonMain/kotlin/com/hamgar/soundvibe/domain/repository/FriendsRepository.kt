package com.hamgar.soundvibe.domain.repository

import com.hamgar.soundvibe.domain.model.Friend
import com.hamgar.soundvibe.domain.model.ListeningSession
import kotlinx.coroutines.flow.StateFlow

/**
 * Backed by [com.hamgar.soundvibe.data.remote.friends.FriendsRealtimeSource]. There is
 * no real backend yet — see that source's default implementation.
 */
interface FriendsRepository {
    val friends: StateFlow<List<Friend>>
    val activeSession: StateFlow<ListeningSession?>

    suspend fun joinSession(sessionId: String)
    suspend fun leaveSession()
}
