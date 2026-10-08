package com.hamgar.soundvibe.data.remote.lyrics

import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.TimeSource

/**
 * A client-side rate limiter, because both services enforce one and it is cheaper to stay
 * under it than to be told off by it.
 *
 * A rolling window of request timestamps: [maxPerWindow] calls may leave within any
 * [windowMs], and the next one waits out the oldest slot rather than failing. The wait is a
 * coroutine [delay], so a queued caller simply resumes when its turn comes — no request is
 * ever sent just to be rejected.
 *
 * [now] is injectable so tests can drive the window without sleeping; production uses the
 * monotonic clock, which is unaffected by the wall clock jumping.
 */
internal class RequestPacer(
    private val maxPerWindow: Int,
    private val windowMs: Long,
    now: (() -> Long)? = null,
) {
    private val origin = TimeSource.Monotonic.markNow()
    private val now: () -> Long = now ?: { origin.elapsedNow().inWholeMilliseconds }

    private val recent = ArrayDeque<Long>()
    private val mutex = Mutex()

    /** Runs [block], once this side's window has room for it. */
    suspend fun <T> permit(block: suspend () -> T): T {
        while (true) {
            val waitMs = mutex.withLock {
                val timestamp = now()
                while (recent.isNotEmpty() && timestamp - recent.first() >= windowMs) {
                    recent.removeFirst()
                }
                if (recent.size < maxPerWindow) {
                    recent.addLast(timestamp)
                    null
                } else {
                    windowMs - (timestamp - recent.first())
                }
            }
            if (waitMs == null) return block()
            delay(waitMs)
        }
    }
}
