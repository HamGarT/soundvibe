package com.hamgar.soundvibe.data.streaming

/** No LiveKit on iOS yet, so tuning in does nothing rather than pretending to work. */
actual class TuneInController {
    actual fun start(url: String, token: String, room: String) = Unit
    actual fun stop() = Unit
}
