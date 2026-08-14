package com.hamgar.soundvibe.data.streaming

import com.hamgar.soundvibe.core.common.logDebug
import com.hamgar.soundvibe.core.network.Server
import com.hamgar.soundvibe.domain.repository.AuthRepository
import com.hamgar.soundvibe.domain.repository.PlaybackRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.time.TimeSource

/**
 * How often to repeat the current track to signaling while it keeps playing.
 *
 * Has to stay comfortably under the server's presence TTL, which is what drops a host whose
 * phone vanished without closing the socket. Two beats of margin means a single lost message
 * does not blink the user off their friends' screens.
 */
private const val HEARTBEAT_MS = 15_000L

/**
 * Keeps `signaling` told about what this user is playing, so friends see it and can tune in.
 *
 * Built on the same principle as [com.hamgar.soundvibe.data.player.PlaybackSessionRecorder]:
 * a collector that lives as long as the process and watches playback, rather than something
 * the UI has to remember to call. Presence that depended on a screen being open would be
 * wrong the moment the user backgrounded the app mid-song.
 *
 * **Pausing is how you disappear.** While playback is paused nothing is announced, and the
 * server's TTL quietly expires the entry — a friend who paused half an hour ago is not
 * listening to anything, and offering to tune into them would lead to silence. Resuming
 * announces immediately, so coming back is instant even though leaving is gradual. This reuses
 * the timeout that already had to exist for phones that lose signal, instead of inventing a
 * second notion of "not really listening" that could disagree with it.
 */
class PresenceAnnouncer(
    playbackRepository: PlaybackRepository,
    private val auth: AuthRepository,
    private val client: PresenceClient,
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) {

    private var lastAnnouncedSongId: String? = null
    private var lastAnnouncedAtMs = 0L

    /**
     * A monotonic clock, not the wall clock: the heartbeat measures an interval, and a
     * timezone change or an NTP correction must not make one look hours overdue or never due.
     */
    private val started = TimeSource.Monotonic.markNow()

    private fun elapsedMs(): Long = started.elapsedNow().inWholeMilliseconds

    init {
        scope.launch {
            playbackRepository.playbackState.collect { state ->
                val song = state.currentSong

                // Nothing loaded: no socket, and no entry on the server either. Closing rather
                // than going quiet makes the user disappear from their friends' screens right
                // away instead of after the TTL.
                if (song == null) {
                    if (client.isRunning) {
                        logDebug(LOG, "playback cleared — closing")
                        client.stop()
                        lastAnnouncedSongId = null
                    }
                    return@collect
                }

                if (!state.isPlaying) return@collect

                // Opening lazily, on the first track actually played, keeps a signed-out or
                // never-listening user from holding a socket open for nothing.
                if (!client.isRunning) {
                    // Read per connection, not held: signaling authenticates with a core access
                    // token and those expire in about fifteen minutes.
                    val token = auth.accessToken()
                    if (token == null) {
                        // Not an error worth surfacing. Plenty of people use this as a local
                        // player and never sign in; they simply have no presence to share.
                        return@collect
                    }
                    logDebug(LOG, "starting, url=${Server.presenceUrl}")
                    client.start(Server.presenceUrl, token) { lastAnnouncedSongId = null }
                }

                val now = elapsedMs()
                val songChanged = song.id != lastAnnouncedSongId
                val dueForHeartbeat = now - lastAnnouncedAtMs >= HEARTBEAT_MS
                if (!songChanged && !dueForHeartbeat) return@collect

                lastAnnouncedSongId = song.id
                lastAnnouncedAtMs = now

                if (songChanged) logDebug(LOG, "announcing ${song.title} — ${song.artist}")

                client.announce(
                    PresenceUpdate(
                        title = song.title,
                        artist = song.artist,
                        album = song.album,
                        durationMs = song.durationMs,
                        positionMs = state.positionMs,
                    ),
                )
            }
        }
    }

    private companion object {
        const val LOG = "[soundvibe-presence]"
    }
}
