package com.hamgar.soundvibe.data.streaming

/**
 * Turns the user's playback into a live broadcast: taps the player, encodes it as Opus, and
 * ships it to `signaling`, which publishes it into their room.
 *
 * The three pieces are separate because each fails differently — the tap can be handed an
 * unexpected audio format, the encoder can be missing on a device, the socket can drop — but
 * they are only ever used together, so this owns the ordering and the lifetime.
 *
 * Nothing runs until [start]. A host who is merely listening on their own is not paying
 * battery, data or CPU for an audience that does not exist; that is what makes "tune in"
 * take a moment to connect, and why it is worth it.
 */
class Broadcaster(
    private val tap: PlayerAudioTap,
    private val broadcastClient: BroadcastClient,
) {

    private var encoder: OpusStreamEncoder? = null

    /** Why the last [start] failed, if it did. */
    var failureReason: String? = null
        private set

    val isBroadcasting: Boolean get() = encoder?.isRunning == true

    /** Whether this device can broadcast at all — see [OpusStreamEncoder.isSupported]. */
    fun isSupported(): Boolean = OpusStreamEncoder.isSupported()

    /**
     * Starts broadcasting to [broadcastUrl], authenticating with the caller's core access
     * token.
     *
     * The socket is opened *before* the encoder starts, so the first frames have somewhere to
     * go instead of filling the buffer while the connection is still being negotiated.
     *
     * @return false when the device has no Opus encoder, in which case nothing is started and
     *   the caller should keep broadcasting out of the UI.
     */
    fun start(broadcastUrl: String, accessToken: String, onClosed: (Throwable?) -> Unit = {}): Boolean {
        if (isBroadcasting) return true
        if (!isSupported()) return false

        val started = OpusStreamEncoder(tap) { frame, _ ->
            // The presentation timestamp is dropped on purpose: frames are sent in order over
            // a single socket, and signaling paces them onto the track itself. Carrying our
            // own clock would only give the two ends something to disagree about.
            broadcastClient.sendFrame(frame)
        }

        // The encoder goes first: if it cannot be configured there is nothing to send, and
        // opening the socket would leave signaling holding a room for a stream that never
        // arrives.
        if (!started.start()) {
            failureReason = started.failure
            return false
        }

        encoder = started
        broadcastClient.start(broadcastUrl, accessToken, onClosed)
        return true
    }

    /** Stops broadcasting and releases the encoder. Safe to call when not broadcasting. */
    fun stop() {
        encoder?.stop()
        encoder = null
        broadcastClient.stop()
    }
}
