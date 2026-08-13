package com.hamgar.soundvibe.domain.repository

import com.hamgar.soundvibe.domain.model.Friend
import com.hamgar.soundvibe.domain.model.FriendRequest
import com.hamgar.soundvibe.domain.model.ListeningSession
import kotlinx.coroutines.flow.StateFlow

/**
 * Friendships, from soundvibe-core.
 *
 * The lists are empty until [refresh] is called — nothing polls, because friendships change
 * when the user does something, not on their own. Presence ("what is X playing") is *not*
 * here: no server reports it yet.
 */
interface FriendsRepository {
    val friends: StateFlow<List<Friend>>

    /** Requests received and unanswered. Ones the user sent are not modelled — see [FriendRequest]. */
    val pendingRequests: StateFlow<List<FriendRequest>>

    val activeSession: StateFlow<ListeningSession?>

    /** Reloads friends and pending requests from the server. */
    suspend fun refresh()

    /** Looks the handle up and sends a request. Throws [com.hamgar.soundvibe.data.remote.friends.FriendsException] if it fails. */
    suspend fun addByHandle(handle: String)

    suspend fun acceptRequest(friendshipId: String)
    suspend fun rejectRequest(friendshipId: String)
    suspend fun removeFriend(friendshipId: String)

    suspend fun joinSession(sessionId: String)
    suspend fun leaveSession()
}
