package com.hamgar.soundvibe.data.remote.friends

import com.hamgar.soundvibe.data.sample.SampleContent
import com.hamgar.soundvibe.domain.model.Friend
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Stand-in for the real-time presence feed (WebSocket/Firestore/etc. — no backend exists
 * yet). The roster is static: nobody ever comes online or changes track.
 *
 * This is the seam [com.hamgar.soundvibe.data.repository.FriendsRepositoryImpl] depends on,
 * so wiring in a live source later only touches this file. Pass `emptyList()` for [initial]
 * to see the real no-friends empty state.
 */
class FriendsRealtimeSource(initial: List<Friend> = SampleContent.friends) {
    private val _friends = MutableStateFlow(initial)
    val friends: StateFlow<List<Friend>> = _friends.asStateFlow()
}
