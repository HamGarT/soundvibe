package com.hamgar.soundvibe.data.repository

import com.hamgar.soundvibe.data.remote.friends.ActiveHostsApi
import com.hamgar.soundvibe.data.remote.friends.FriendsApi
import com.hamgar.soundvibe.data.streaming.TuneInController
import com.hamgar.soundvibe.domain.model.Friend
import com.hamgar.soundvibe.domain.model.FriendRequest
import com.hamgar.soundvibe.domain.model.ListeningSession
import com.hamgar.soundvibe.domain.model.liveNowPlayingSong
import com.hamgar.soundvibe.domain.repository.FriendsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Friendships from soundvibe-core, crossed with who is broadcasting right now from signaling.
 *
 * The two come from different services on purpose: core owns identity and permissions, while
 * only signaling knows who currently holds a live socket. `GET /rooms/active` already filters
 * by permission, so a friend who excluded this user simply never appears as live — the same
 * gate that guards their audio also guards the fact that they are listening at all.
 *
 * There is still no *track* metadata: the server knows somebody is broadcasting, not what they
 * are playing. So a live friend shows as online with no title yet.
 */
class FriendsRepositoryImpl(
    private val api: FriendsApi,
    private val activeHosts: ActiveHostsApi,
    private val tuneIn: TuneInController,
) : FriendsRepository {

    private val _friends = MutableStateFlow<List<Friend>>(emptyList())
    override val friends: StateFlow<List<Friend>> = _friends.asStateFlow()

    private val _requests = MutableStateFlow<List<FriendRequest>>(emptyList())
    override val pendingRequests: StateFlow<List<FriendRequest>> = _requests.asStateFlow()

    private val _activeSession = MutableStateFlow<ListeningSession?>(null)
    override val activeSession: StateFlow<ListeningSession?> = _activeSession.asStateFlow()

    override suspend fun refresh() {
        // Who is live, so the roster can be marked up as it is built. A failure here leaves
        // everyone looking offline rather than failing the whole refresh: the friend list is
        // still worth showing without presence.
        val live = runCatching { activeHosts.activeHosts().associateBy { it.hostId } }
            .getOrDefault(emptyMap())

        _friends.value = api.listFriends().map { dto ->
            Friend(
                id = dto.userId,
                // Falls back to the handle so a row is never blank: display_name is optional
                // on the server and plenty of accounts will never set one.
                displayName = dto.displayName?.takeIf { it.isNotBlank() } ?: dto.username,
                avatarUrl = dto.avatarUrl,
                username = dto.username,
                friendshipId = dto.friendshipId,
                // A placeholder track: it is what makes `isOnline` true, and the screen keys
                // its "on the turntable" section off that. The server does not report titles
                // yet, so there is nothing truer to put here.
                nowPlaying = live[dto.userId]?.let { liveNowPlayingSong() },
            )
        }
        _requests.value = api.pendingRequests().map { dto ->
            FriendRequest(
                friendshipId = dto.friendshipId,
                userId = dto.userId,
                username = dto.username,
                displayName = dto.displayName?.takeIf { it.isNotBlank() } ?: dto.username,
                avatarUrl = dto.avatarUrl,
            )
        }
    }

    override suspend fun addByHandle(handle: String) {
        // Two calls because core has no "befriend by username" endpoint, and should not: the
        // handle is a lookup key for humans, while the friendship is between account ids.
        val profile = api.findByHandle(handle)
        api.sendRequest(profile.id)
    }

    override suspend fun acceptRequest(friendshipId: String) {
        api.accept(friendshipId)
        refresh()
    }

    override suspend fun rejectRequest(friendshipId: String) {
        api.reject(friendshipId)
        refresh()
    }

    override suspend fun removeFriend(friendshipId: String) {
        api.remove(friendshipId)
        refresh()
    }

    override suspend fun joinSession(sessionId: String) {
        val friend = friends.value.find { it.id == sessionId } ?: return

        // The token is minted by signaling only after core agrees this user may listen, so a
        // null here is a refusal — the friend stopped sharing, or revoked permission between
        // the list being drawn and the tap.
        val room = activeHosts.joinToken(sessionId) ?: return

        tuneIn.start(room.livekitUrl, room.token, room.room)
        _activeSession.value = ListeningSession(
            id = sessionId,
            host = friend,
            currentSong = friend.nowPlaying,
            isInSync = true,
        )
    }

    override suspend fun leaveSession() {
        tuneIn.stop()
        _activeSession.value = null
    }
}
