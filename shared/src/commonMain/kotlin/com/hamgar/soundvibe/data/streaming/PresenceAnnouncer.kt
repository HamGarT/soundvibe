package com.hamgar.soundvibe.data.streaming

import com.hamgar.soundvibe.core.common.logDebug
import com.hamgar.soundvibe.core.network.Server
import com.hamgar.soundvibe.domain.repository.AuthRepository
import com.hamgar.soundvibe.domain.repository.BroadcastRepository
import com.hamgar.soundvibe.domain.repository.PlaybackRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlin.math.abs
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
 * **Nothing is announced unless the user is sharing.** Presence used to follow playback alone,
 * which meant that simply having music on told every friend what you were listening to, with no
 * way to stop it — the SHARE button governed the audio and nothing governed this. Being visible
 * is the thing a user needs a switch for, so it is the same switch: SHARE off, and there is no
 * socket open and no entry on the server at all.
 *
 * **Pausing is how you disappear** while still sharing. Nothing is announced during a pause and
 * the server's TTL quietly expires the entry — a friend who paused half an hour ago is not
 * listening to anything, and offering to tune into them would lead to silence. Resuming
 * announces immediately, so coming back is instant even though leaving is gradual. That reuses
 * the timeout that had to exist anyway for phones that lose signal, instead of inventing a
 * second notion of "not really listening" that could disagree with it.
 */
class PresenceAnnouncer(
    playbackRepository: PlaybackRepository,
    private val broadcast: BroadcastRepository,
    private val auth: AuthRepository,
    private val client: PresenceClient,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) {

    private var lastAnnouncedSongId: String? = null
    private var lastAnnouncedAtMs = 0L
    private var lastAnnouncedPositionMs = 0L
    private var lastAnnouncedPlaying: Boolean? = null

    private val isSharing: Boolean get() = broadcast.isSharing.value

    /** Orders arrive on the socket's reader, which must not block while a broadcast starts. */
    private val commandScope: CoroutineScope get() = scope

    /**
     * A monotonic clock, not the wall clock: the heartbeat measures an interval, and a
     * timezone change or an NTP correction must not make one look hours overdue or never due.
     */
    private val started = TimeSource.Monotonic.markNow()

    private fun elapsedMs(): Long = started.elapsedNow().inWholeMilliseconds

    /**
     * Acts on an order from signaling.
     *
     * This is what makes publish-on-demand possible from the phone's side: the server is the
     * only party that knows when somebody actually tuned in, and this socket is already open
     * because the user is sharing, so it is the natural way to be told.
     *
     * Runs on the socket's reader coroutine, so it must not block — starting a broadcast is
     * launched rather than awaited.
     */
    private fun onCommand(command: PresenceCommand) {
        // Sharing may have been switched off between the server deciding and this arriving.
        // The user's choice wins: an order to broadcast is a request, not an instruction.
        if (!isSharing) {
            logDebug(LOG, "ignoring $command — not sharing")
            return
        }

        when (command) {
            is PresenceCommand.Listeners -> {
                logDebug(LOG, "audience: ${command.ids.size}")
                broadcast.onListenersChanged(command.ids)
            }

            is PresenceCommand.StartBroadcast -> commandScope.launch {
                logDebug(LOG, "somebody tuned in — starting to broadcast")
                broadcast.start()
            }

            is PresenceCommand.StopBroadcast -> {
                logDebug(LOG, "no listeners left — stopping the broadcast")
                broadcast.stop()
            }
        }
    }

    init {
        scope.launch {
            combine(
                playbackRepository.playbackState,
                broadcast.isSharing,
            ) { state, isSharing -> state to isSharing }.collect { (state, isSharing) ->
                val song = state.currentSong

                // Not sharing, or nothing loaded: no socket, and no entry on the server either.
                //
                // Closing rather than just going quiet is the point. Going quiet would leave
                // the last announced track visible to friends for the whole TTL, so turning
                // sharing off would take most of a minute to take effect — and a privacy
                // switch that works in forty-five seconds is not one people can trust. The
                // server drops the entry the moment the socket closes.
                if (song == null || !isSharing) {
                    if (client.isRunning) {
                        logDebug(LOG, if (isSharing) "playback cleared — closing" else "sharing off — closing")
                        client.stop()
                        lastAnnouncedSongId = null
                        lastAnnouncedPositionMs = 0L
                        lastAnnouncedPlaying = null
                    }
                    return@collect
                }

                // Opening lazily, on the first track actually played, keeps a signed-out or
                // never-listening user from holding a socket open for nothing.
                if (!client.isRunning) {
                    if (!state.isPlaying) return@collect
                    // Read per connection, not held: signaling authenticates with a core access
                    // token and those expire in about fifteen minutes.
                    val token = auth.accessToken()
                    if (token == null) {
                        // Not an error worth surfacing. Plenty of people use this as a local
                        // player and never sign in; they simply have no presence to share.
                        return@collect
                    }
                    logDebug(LOG, "starting, url=${Server.presenceUrl}")
                    client.start(
                        url = Server.presenceUrl,
                        accessToken = token,
                        onCommand = ::onCommand,
                        onClosed = {
                            lastAnnouncedSongId = null
                            lastAnnouncedPlaying = null
                        },
                    )
                }

                val now = elapsedMs()
                val songChanged = song.id != lastAnnouncedSongId
                val playStateChanged = state.isPlaying != lastAnnouncedPlaying
                val positionChanged = abs(state.positionMs - lastAnnouncedPositionMs) >= 1_000L
                if (!state.isPlaying) {
                    if (!songChanged && !positionChanged && !playStateChanged) return@collect
                } else {
                    val dueForHeartbeat = now - lastAnnouncedAtMs >= HEARTBEAT_MS
                    val expectedPosition = lastAnnouncedPositionMs + (now - lastAnnouncedAtMs)
                    val drifted = abs(state.positionMs - expectedPosition) >= 1_000L
                    if (!songChanged && !dueForHeartbeat && !drifted && !playStateChanged) return@collect
                }

                lastAnnouncedSongId = song.id
                lastAnnouncedAtMs = now
                lastAnnouncedPositionMs = state.positionMs
                lastAnnouncedPlaying = state.isPlaying

                if (songChanged) logDebug(LOG, "announcing ${song.title} — ${song.artist}")

                client.announce(
                    PresenceUpdate(
                        title = song.title,
                        artist = song.artist,
                        album = song.album,
                        durationMs = song.durationMs,
                        positionMs = state.positionMs,
                        albumArtUri = song.albumArtUri
                            ?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
                            .orEmpty(),
                        isPlaying = state.isPlaying,
                    ),
                )
            }
        }
    }

    private companion object {
        const val LOG = "[soundvibe-presence]"
    }
}
