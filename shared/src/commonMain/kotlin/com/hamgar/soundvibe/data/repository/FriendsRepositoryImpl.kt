package com.hamgar.soundvibe.data.repository

import com.hamgar.soundvibe.data.remote.friends.FriendsRealtimeSource
import com.hamgar.soundvibe.domain.model.Friend
import com.hamgar.soundvibe.domain.model.ListeningSession
import com.hamgar.soundvibe.domain.repository.FriendsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class FriendsRepositoryImpl(
    private val realtimeSource: FriendsRealtimeSource,
) : FriendsRepository {

    override val friends: StateFlow<List<Friend>> = realtimeSource.friends

    private val _activeSession = MutableStateFlow<ListeningSession?>(null)
    override val activeSession: StateFlow<ListeningSession?> = _activeSession.asStateFlow()

    override suspend fun joinSession(sessionId: String) {
        val friend = friends.value.find { it.id == sessionId } ?: return
        _activeSession.value = ListeningSession(
            id = sessionId,
            host = friend,
            currentSong = friend.nowPlaying,
            isInSync = true,
        )
    }

    override suspend fun leaveSession() {
        _activeSession.value = null
    }
}
