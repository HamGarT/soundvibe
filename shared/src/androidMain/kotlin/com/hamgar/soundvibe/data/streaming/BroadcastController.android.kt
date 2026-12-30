package com.hamgar.soundvibe.data.streaming

import com.hamgar.soundvibe.core.common.logDebug
import com.hamgar.soundvibe.data.player.AudioPlayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Drives [Broadcaster], which owns the tap, the encoder and the socket.
 *
 * The tap comes off the same [AudioPlayer] the user is listening through — that is the whole
 * point: friends hear the decoded audio of the file already playing, not a microphone.
 */
actual class BroadcastController(
    audioPlayer: AudioPlayer,
    broadcastClient: BroadcastClient,
) {

    private val broadcaster = Broadcaster(audioPlayer.audioTap, broadcastClient)

    private companion object {
        const val LOG = "[soundvibe-broadcast]"
    }

    private val _isBroadcasting = MutableStateFlow(false)
    actual val isBroadcasting: StateFlow<Boolean> = _isBroadcasting.asStateFlow()

    actual fun isSupported(): Boolean = broadcaster.isSupported()

    /** Why the last [start] returned false, for the UI to show instead of failing silently. */
    actual val failureReason: String? get() = broadcaster.failureReason

    actual fun start(url: String, accessToken: String): Boolean {
        val started = broadcaster.start(url, accessToken) { failure ->
            _isBroadcasting.value = false
            if (failure != null) {
                logDebug(LOG, "socket closed: ${failure::class.simpleName}: ${failure.message}")
            }
        }
        _isBroadcasting.value = started
        return started
    }

    actual fun stop() {
        broadcaster.stop()
        _isBroadcasting.value = false
    }
}
