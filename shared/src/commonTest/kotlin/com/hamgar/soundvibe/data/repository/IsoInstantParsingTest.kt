package com.hamgar.soundvibe.data.repository

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * The timestamp on a friend's last played track, as core writes it.
 *
 * Worth its own tests because the parsing is hand-rolled — kotlinx-datetime is not a
 * dependency and one field did not seem worth adding it for — and because the failure it
 * guards against is quiet: a date arithmetic slip does not throw, it just tells the user their
 * friend listened to something three years ago.
 */
class IsoInstantParsingTest {

    @Test
    fun `reads the format Go writes for a timestamptz`() {
        // 2026-08-19T04:53:36Z. Checked against a known epoch value rather than against the
        // same arithmetic run twice, which would only prove it agrees with itself.
        assertEquals(1_787_115_216_000L, parseIsoInstantMillis("2026-08-19T04:53:36.781889+00:00"))
        assertEquals(1_787_115_216_000L, parseIsoInstantMillis("2026-08-19T04:53:36Z"))
    }

    @Test
    fun `handles the epoch, leap days and century boundaries`() {
        assertEquals(0L, parseIsoInstantMillis("1970-01-01T00:00:00Z"))
        // 2000 is a leap year (divisible by 400) and 1900 was not — the two cases a
        // hand-written civil-date conversion gets wrong.
        assertEquals(951_782_400_000L, parseIsoInstantMillis("2000-02-29T00:00:00Z"))
        assertEquals(946_684_800_000L, parseIsoInstantMillis("2000-01-01T00:00:00Z"))
        assertEquals(1_709_164_800_000L, parseIsoInstantMillis("2024-02-29T00:00:00Z"))
    }

    @Test
    fun `returns null rather than a wrong time when it cannot parse`() {
        // The row simply shows no time in this case. A garbage number would be worse: it
        // would render as a confident "3d ago".
        assertNull(parseIsoInstantMillis(""))
        assertNull(parseIsoInstantMillis("not a date"))
        assertNull(parseIsoInstantMillis("2026-08-19"))
    }
}
