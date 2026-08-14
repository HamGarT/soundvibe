package com.hamgar.soundvibe.domain.repository

import com.hamgar.soundvibe.domain.model.Friend
import com.hamgar.soundvibe.domain.model.FriendRequest
import com.hamgar.soundvibe.domain.model.ListeningSession
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * Friendships from soundvibe-core, marked up with presence from signaling.
 *
 * The lists are empty until [refresh] is called. Friendships change when the user does
 * something, so nothing polls them; presence changes on *other people's* phones, which is what
 * [liveUpdates] is for.
 */
interface FriendsRepository {
    val friends: StateFlow<List<Friend>>

    /**
     * Keeps [friends] marked up with who is listening, for as long as it is collected.
     *
     * Collecting opens a socket to signaling and applies what it pushes; cancelling closes it.
     * Emits nothing useful — the results land in [friends] — so callers collect it purely to
     * keep it running while a screen that cares is on show.
     */
    fun liveUpdates(): Flow<Unit>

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
