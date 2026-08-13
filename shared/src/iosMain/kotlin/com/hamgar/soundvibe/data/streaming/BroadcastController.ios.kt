package com.hamgar.soundvibe.data.streaming

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Not implemented on iOS: there is no audio tap and no Opus encoder here yet, so there is
 * nothing to broadcast.
 *
 * [isSupported] returning false is what keeps the UI honest — the share control hides rather
 * than offering something that would silently do nothing.
 */
actual class BroadcastController {

    private val _isBroadcasting = MutableStateFlow(false)
    actual val isBroadcasting: StateFlow<Boolean> = _isBroadcasting.asStateFlow()

    actual val failureReason: String? = null

    actual val lastError: StateFlow<String?> = MutableStateFlow(null).asStateFlow()

    actual fun isSupported(): Boolean = false

    actual fun start(url: String, accessToken: String): Boolean = false

    actual fun stop() = Unit
}
