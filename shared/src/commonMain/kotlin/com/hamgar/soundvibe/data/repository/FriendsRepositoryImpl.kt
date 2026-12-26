package com.hamgar.soundvibe.data.repository

import com.hamgar.soundvibe.data.remote.friends.ActiveHostDto
import com.hamgar.soundvibe.data.remote.friends.ActiveHostsApi
import com.hamgar.soundvibe.data.remote.friends.ActiveHostsSocket
import com.hamgar.soundvibe.data.remote.friends.FriendDto
import com.hamgar.soundvibe.data.remote.friends.FriendsApi
import com.hamgar.soundvibe.data.remote.friends.LastPlayedDto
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
    private var liveHosts: Map<String, ActiveHostDto> = emptyMap()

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

    override suspend fun refreshPresence() {
        applyActiveHosts(activeHosts.activeHosts().associateBy { it.hostId })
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
            positionMs = friend.positionMs,
            isHostPlaying = liveHosts[sessionId]?.isPlaying ?: (friend.nowPlaying != null),
        )
    }

    override suspend fun leaveSession() {
        val hostId = _activeSession.value?.id

        // Locally first: the user tapped Leave and the audio has to stop now, whatever the
        // network is doing.
        tuneIn.stop()
        _activeSession.value = null

        // Then the courtesy call, which is the host's business rather than this user's: it is
        // what drops them from LIVE back to ON straight away instead of when signaling next
        // asks the SFU. Swallowed on failure — the fallback covers it, and the person who
        // just left has nothing to do about it either way.
        if (hostId != null) {
            runCatching { activeHosts.leave(hostId) }
        }
    }

    /**
     * Rebuilds the friend list from the cached roster plus whoever is currently listening.
     *
     * The single place presence lands, whether it arrived by poll or by push, so the two paths
     * cannot drift into showing different things.
     */
    private fun applyActiveHosts(live: Map<String, ActiveHostDto>) {
        liveHosts = live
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
                positionMs = live[dto.userId]?.positionMs ?: 0L,
                // Only meaningful while they are *not* live; the row shows one or the other.
                // Kept on every friend anyway so a friend who drops off the active list
                // between two refreshes has something to fall back to.
                lastPlayedSong = dto.lastPlayed?.toSong(dto.userId),
                lastPlayedAt = dto.lastPlayed?.playedAt?.let(::parseIsoInstantMillis),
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
            val activeHost = liveHosts[host.id]
            session.copy(
                host = host,
                currentSong = host.nowPlaying ?: session.currentSong,
                positionMs = if (host.nowPlaying != null) host.positionMs else session.positionMs,
                isHostPlaying = activeHost?.isPlaying ?: session.isHostPlaying,
            )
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
/**
 * The last track a friend shared, shaped as a [Song] for the same reason as [toNowPlaying]:
 * the row that draws it already knows how to draw one.
 */
private fun LastPlayedDto.toSong(hostId: String): Song = Song(
    id = "last:$hostId",
    uri = "",
    title = title,
    artist = artist,
    album = album,
    durationMs = 0,
    format = AudioFormat.OTHER,
    sizeBytes = 0,
)

/**
 * Reads the timestamp core sends — RFC 3339, which is what Go's `encoding/json` writes for a
 * `time.Time` — into epoch millis, which is what the app formats relative times from.
 *
 * Hand-parsed rather than pulling in kotlinx-datetime for one field. Returns null on anything
 * unexpected, which the row already handles by simply not showing a time.
 */
internal fun parseIsoInstantMillis(raw: String): Long? = runCatching {
    // "2026-08-19T04:53:36.781889+00:00" / "...Z" — date and time split at the T, the offset
    // dropped because core always sends UTC (its columns are timestamptz and it stores now()).
    val date = raw.substringBefore('T')
    val time = raw.substringAfter('T').takeWhile { it.isDigit() || it == ':' || it == '.' }

    val (year, month, day) = date.split('-').map { it.toInt() }
    val parts = time.split(':')
    val hour = parts[0].toInt()
    val minute = parts[1].toInt()
    val second = parts.getOrNull(2)?.substringBefore('.')?.toIntOrNull() ?: 0

    // Days since the epoch by civil-date arithmetic (Howard Hinnant's days_from_civil): no
    // date library, no leap-year table, and correct for any date this app will ever see.
    val y = if (month <= 2) year - 1 else year
    val era = (if (y >= 0) y else y - 399) / 400
    val yoe = y - era * 400
    val doy = (153 * (if (month > 2) month - 3 else month + 9) + 2) / 5 + day - 1
    val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
    val days = era * 146_097L + doe - 719_468L

    ((days * 86_400L) + hour * 3_600L + minute * 60L + second) * 1_000L
}.getOrNull()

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
    albumArtUri = albumArtUri.takeIf { it.isNotBlank() },
)
