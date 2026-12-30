package com.hamgar.soundvibe.data.streaming

import kotlinx.coroutines.flow.StateFlow

/**
 * Starts and stops sharing what the user is playing.
 *
 * An `expect` because the whole pipeline underneath it is platform code — the ExoPlayer tap
 * and the `MediaCodec` Opus encoder are Android-only, and iOS has no equivalent yet. Above
 * this line nothing knows that: the view model just asks to go live.
 */
expect class BroadcastController {
    val isBroadcasting: StateFlow<Boolean>

    /** False when the device cannot encode Opus, in which case sharing must stay hidden. */
    fun isSupported(): Boolean

    /** Why the last [start] returned false, if it did. */
    val failureReason: String?

    fun start(url: String, accessToken: String): Boolean
    fun stop()
}
