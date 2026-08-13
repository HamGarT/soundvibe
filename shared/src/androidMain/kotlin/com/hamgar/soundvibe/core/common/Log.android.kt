package com.hamgar.soundvibe.core.common

import android.util.Log

/**
 * Warning level, deliberately, for what is really debug output.
 *
 * The test device (EMUI) drops `System.out`, `Log.d` **and** `Log.i` from third-party apps —
 * verified by injecting a log from the shell at info level and watching it vanish too. Only
 * warnings and errors survive, so diagnostics that must be readable on a real phone go out at
 * warning level. Noisy in principle; the alternative was being unable to tell a broadcast that
 * never connected from one that worked.
 */
actual fun logDebug(tag: String, message: String) {
    Log.w(tag, message)
}
