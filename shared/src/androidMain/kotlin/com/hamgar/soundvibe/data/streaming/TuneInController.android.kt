package com.hamgar.soundvibe.data.streaming

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Wraps [TuneInSession], which owns the LiveKit room. */
actual class TuneInController(context: Context) {

    private val session = TuneInSession(
        context = context.applicationContext,
        // Its own scope rather than a screen's: leaving the Friends screen must not silently
        // end a session the user is still listening to.
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Main),
    )

    /** Connection state, for the UI to tell "connecting" apart from silence. */
    val state = session.state

    actual fun start(url: String, token: String, room: String) {
        session.start(url = url, token = token, roomName = room)
    }

    actual fun stop() {
        session.stop()
    }
}
