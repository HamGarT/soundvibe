package com.hamgar.soundvibe.core.common

/** Wall-clock epoch millis. Its own seam (rather than kotlinx-datetime) since play-history
 *  timestamps are the only caller today — see [com.hamgar.soundvibe.domain.usecase.stats]. */
expect fun currentTimeMillis(): Long

/**
 * The device's current offset from UTC, in millis. Adding it to an epoch timestamp gives
 * "local millis", which is all that is needed to find local midnight by integer division.
 *
 * Exists so the stats chart can bucket plays by *local* day: bucketing on raw UTC would move
 * every evening play into tomorrow's column for anyone west of Greenwich. A full date library
 * would also solve this, but this is the only calendar arithmetic in the app so far.
 */
expect fun currentUtcOffsetMillis(): Long

/** Device time zone's offset at the recorded instant, including daylight-saving changes. */
expect fun utcOffsetMillisAt(epochMs: Long): Long
