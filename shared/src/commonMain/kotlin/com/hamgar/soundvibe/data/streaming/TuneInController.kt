package com.hamgar.soundvibe.data.streaming

/**
 * Joins a friend's room and plays what they are broadcasting.
 *
 * An `expect` for the same reason as [BroadcastController]: subscribing goes through the
 * LiveKit Android SDK, and iOS has no equivalent wired yet.
 */
expect class TuneInController {
    fun start(url: String, token: String, room: String)
    fun stop()
}
