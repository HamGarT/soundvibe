package com.hamgar.soundvibe.core.common

/**
 * Debug logging that actually reaches the platform log.
 *
 * `println` is not enough: on Android it goes to `System.out`, which several vendor ROMs —
 * this project's test device among them — drop instead of forwarding to logcat. That made a
 * working broadcast and a silently failing one look identical while debugging.
 */
expect fun logDebug(tag: String, message: String)
