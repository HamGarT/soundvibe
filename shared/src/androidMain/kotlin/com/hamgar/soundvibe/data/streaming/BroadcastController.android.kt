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

    private val _lastError = MutableStateFlow<String?>(null)
    actual val lastError: StateFlow<String?> = _lastError.asStateFlow()

    actual fun isSupported(): Boolean = broadcaster.isSupported()

    /** Why the last [start] returned false, for the UI to show instead of failing silently. */
    actual val failureReason: String? get() = broadcaster.failureReason

    actual fun start(url: String, accessToken: String): Boolean {
        _lastError.value = null
        val started = broadcaster.start(url, accessToken) { failure ->
            // The socket closed — the host lost signal, the handshake was refused, or the
            // server went away. The flow has to follow, or the button would keep claiming to
            // be live with nothing going out; and the reason has to surface, or the only
            // symptom is LIVE flicking back to SHARE.
            _isBroadcasting.value = false
            if (failure != null) {
                logDebug(LOG, "socket closed: ${failure::class.simpleName}: ${failure.message}")
                _lastError.value = "Stream dropped: ${failure::class.simpleName}: ${failure.message}"
            }
        }
        _isBroadcasting.value = started
        return started
    }

    actual fun stop() {
        _lastError.value = null
        broadcaster.stop()
        _isBroadcasting.value = false
    }
}
