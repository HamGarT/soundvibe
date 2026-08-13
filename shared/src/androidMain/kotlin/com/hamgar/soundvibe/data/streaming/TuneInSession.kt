package com.hamgar.soundvibe.data.streaming

import android.content.Context
import io.livekit.android.LiveKit
import io.livekit.android.RoomOptions
import io.livekit.android.events.RoomEvent
import io.livekit.android.events.collect
import io.livekit.android.room.Room
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Listens to a friend's broadcast — the other half of [Broadcaster].
 *
 * This side is an ordinary LiveKit subscriber: it joins the friend's room with a token from
 * signaling's `/rooms/join` and plays whatever arrives. The audio was encoded once on the
 * host's phone and has not been touched since, by signaling or by the SFU.
 *
 * **It never publishes.** The LiveKit SDK is the same library used for video calls, so it can
 * open a microphone and a camera; this app removes both permissions in its manifest, and
 * nothing here asks for them. If broadcasting ever moves back into the SDK, the build breaks
 * on the missing permission rather than quietly shipping a music app that records you.
 */
class TuneInSession(
    private val context: Context,
    private val scope: CoroutineScope,
) {

    /** What the UI needs to distinguish "connecting…" from silence. */
    enum class State { Idle, Connecting, Listening, HostLeft, Failed }

    private val _state = MutableStateFlow(State.Idle)
    val state: StateFlow<State> = _state.asStateFlow()

    private var room: Room? = null
    private var events: Job? = null

    /**
     * Joins [roomName] and starts playing.
     *
     * Tune-in is not instant and cannot be: the host only starts publishing once somebody
     * wants to listen, so there is a moment where the room exists and no audio is flowing
     * yet. That is what [State.Connecting] is for — without it the wait reads as a bug.
     */
    fun start(url: String, token: String, roomName: String) {
        if (room != null) return
        _state.value = State.Connecting

        val session = LiveKit.create(
            appContext = context.applicationContext,
            options = RoomOptions(
                // Nothing is captured on this side. The grants in the token already forbid
                // publishing; this makes the intent visible at the call site too.
                audioTrackCaptureDefaults = null,
                videoTrackCaptureDefaults = null,
            ),
        )
        room = session

        events = scope.launch {
            session.events.collect { event ->
                when (event) {
                    is RoomEvent.TrackSubscribed -> _state.value = State.Listening

                    // The host stopping is the common ending, and the one that used to be
                    // indistinguishable from a broken app: audio simply stopped. Saying so
                    // explicitly is the whole reason this is a state machine and not a
                    // boolean.
                    is RoomEvent.TrackUnsubscribed,
                    is RoomEvent.ParticipantDisconnected,
                    -> _state.value = State.HostLeft

                    is RoomEvent.Disconnected -> {
                        _state.value = if (_state.value == State.Listening) State.HostLeft else State.Failed
                    }

                    else -> Unit
                }
            }
        }

        scope.launch {
            runCatching { session.connect(url, token) }
                .onFailure { _state.value = State.Failed }
        }
    }

    /** Leaves the room. Safe to call when not listening. */
    fun stop() {
        events?.cancel()
        events = null
        room?.disconnect()
        room?.release()
        room = null
        _state.value = State.Idle
    }
}
