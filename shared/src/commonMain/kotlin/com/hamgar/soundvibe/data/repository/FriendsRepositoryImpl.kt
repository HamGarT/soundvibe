package com.hamgar.soundvibe.data.repository

import com.hamgar.soundvibe.data.remote.friends.ActiveHostDto
import com.hamgar.soundvibe.data.remote.friends.ActiveHostsApi
import com.hamgar.soundvibe.data.remote.friends.ActiveHostsSocket
import com.hamgar.soundvibe.data.remote.friends.FriendDto
import com.hamgar.soundvibe.data.remote.friends.FriendsApi
import com.hamgar.soundvibe.data.remote.friends.PendingRequestDto
import com.hamgar.soundvibe.data.streaming.TuneInController
import com.hamgar.soundvibe.domain.model.AudioFormat
import com.hamgar.soundvibe.domain.model.Friend
import com.hamgar.soundvibe.domain.model.FriendRequest
import com.hamgar.soundvibe.domain.model.ListeningSession
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.repository.FriendsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * Friendships from soundvibe-core, crossed with who is listening right now from signaling.
 *
 * The two come from different services on purpose: core owns identity and permissions, while
 * only signaling holds the sockets that say who is listening and to what. Both the polled
 * endpoint and the pushed socket filter by permission server-side, so a friend who excluded
 * this user simply never appears as active — the same gate that guards their audio also guards
 * the fact that they are listening at all.
 */
class FriendsRepositoryImpl(
    private val api: FriendsApi,
    private val activeHosts: ActiveHostsApi,
    private val activeHostsSocket: ActiveHostsSocket,
    private val tuneIn: TuneInController,
) : FriendsRepository {

    /**
     * The roster as core last described it, before presence is layered on.
     *
     * Kept so a push can re-mark the friend list without another round trip to core: who is
     * listening changes every few minutes, who your friends are changes almost never, and
     * re-fetching friendships on every push would put that traffic on core for nothing.
     */
    private var roster: List<FriendDto> = emptyList()

    private val _friends = MutableStateFlow<List<Friend>>(emptyList())
    override val friends: StateFlow<List<Friend>> = _friends.asStateFlow()

    private val _requests = MutableStateFlow<List<FriendRequest>>(emptyList())
    override val pendingRequests: StateFlow<List<FriendRequest>> = _requests.asStateFlow()

    private val _sentRequests = MutableStateFlow<List<FriendRequest>>(emptyList())
    override val sentRequests: StateFlow<List<FriendRequest>> = _sentRequests.asStateFlow()

    private val _activeSession = MutableStateFlow<ListeningSession?>(null)
    override val activeSession: StateFlow<ListeningSession?> = _activeSession.asStateFlow()

    override fun liveUpdates(): Flow<Unit> = activeHostsSocket.updates().map { hosts ->
        // The push carries presence only. Crossing it with the roster core last gave us is what
        // turns it into rows on screen, and it is why `roster` is kept: the alternative is a
        // friendships round trip per push.
        applyActiveHosts(hosts.associateBy { it.hostId })
    }

    override suspend fun refresh() {
        // Who is live, so the roster can be marked up as it is built. A failure here leaves
        // everyone looking offline rather than failing the whole refresh: the friend list is
        // still worth showing without presence.
        val live = runCatching { activeHosts.activeHosts().associateBy { it.hostId } }
            .getOrDefault(emptyMap())

        roster = api.listFriends()
        applyActiveHosts(live)
        _requests.value = api.pendingRequests().map { it.toFriendRequest() }

        // Its own call, and allowed to fail on its own: sent requests live on a screen the
        // user has to open, while the roster is what the friends page is made of. A server
        // that answered the roster but not this should still draw the page.
        _sentRequests.value = runCatching { api.sentRequests() }
            .getOrElse { emptyList() }
            .map { it.toFriendRequest() }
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

    /**
     * Cancels a request this user sent.
     *
     * `reject` is the same endpoint the receiving side calls: core deletes the row whichever
     * end asks, and the row is what makes the pair unable to try again.
     */
    override suspend fun cancelRequest(friendshipId: String) {
        api.reject(friendshipId)
        refresh()
    }

    override suspend fun removeFriend(friendshipId: String) {
        api.remove(friendshipId)
        refresh()
    }

    private fun PendingRequestDto.toFriendRequest() =
        FriendRequest(
            friendshipId = friendshipId,
            userId = userId,
            username = username,
            // A blank display name is the server saying "there isn't one"; the handle is
            // always there and is what the person is known by anyway.
            displayName = displayName?.takeIf { it.isNotBlank() } ?: username,
            avatarUrl = avatarUrl,
        )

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

    /**
     * Rebuilds the friend list from the cached roster plus whoever is currently listening.
     *
     * The single place presence lands, whether it arrived by poll or by push, so the two paths
     * cannot drift into showing different things.
     */
    private fun applyActiveHosts(live: Map<String, ActiveHostDto>) {
        _friends.value = roster.map { dto ->
            Friend(
                id = dto.userId,
                // Falls back to the handle so a row is never blank: display_name is optional
                // on the server and plenty of accounts will never set one.
                displayName = dto.displayName?.takeIf { it.isNotBlank() } ?: dto.username,
                avatarUrl = dto.avatarUrl,
                username = dto.username,
                friendshipId = dto.friendshipId,
                nowPlaying = live[dto.userId]?.toNowPlaying(),
            )
        }
        syncActiveSession()
    }

    /**
     * Carries a fresh roster through to the session the user is listening to.
     *
     * [joinSession] copies the host's track in as it was at the moment of the tap, and without
     * this it stays that way for the whole session: the audio moved on to the next song while
     * the card kept naming the one that was playing when you tuned in.
     *
     * A host who has dropped off the active list keeps their last known track on screen rather
     * than blanking it. Presence lapses for boring reasons — a missed heartbeat, a lift, a
     * tunnel — and the audio usually keeps playing straight through; emptying the card every
     * time would make a working stream look broken. When the host really has gone, that is
     * [com.hamgar.soundvibe.data.streaming.TuneInSession]'s news to break, and it hears it
     * from the room itself rather than from a poll.
     */
    private fun syncActiveSession() {
        _activeSession.update { session ->
            if (session == null) return@update null
            val host = _friends.value.find { it.id == session.id } ?: return@update session
            session.copy(host = host, currentSong = host.nowPlaying ?: session.currentSong)
        }
    }
}

/**
 * The track a friend is broadcasting, as a [Song] the existing screens can render.
 *
 * Not a library song and deliberately shaped like one anyway: `nowPlaying` being non-null is
 * what marks a friend as online, and the friends row, the turntable and the tune-in card all
 * already know how to draw a [Song]. Giving presence its own type would mean teaching all
 * three about a second one for no gain.
 *
 * [Song.uri] stays empty because there is nothing local to play — this describes a stream that
 * arrives over LiveKit, and anything that tried to open it as a file would be wrong to.
 */
private fun ActiveHostDto.toNowPlaying(): Song = Song(
    // Namespaced by host so two friends playing the same track are not the same Song to
    // whatever keys a list on the id.
    id = "live:$hostId",
    uri = "",
    // Near-unreachable now that the active list comes from presence, which never stores a
    // blank title. Kept as a floor because an empty row would read as a rendering fault.
    title = title.ifBlank { "Listening" },
    artist = artist,
    album = album,
    durationMs = durationMs,
    format = AudioFormat.OTHER,
    sizeBytes = 0,
)
