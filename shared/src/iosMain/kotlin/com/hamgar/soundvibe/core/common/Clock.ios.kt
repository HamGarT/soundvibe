package com.hamgar.soundvibe.core.common

import platform.Foundation.NSDate
import platform.Foundation.NSTimeZone
import platform.Foundation.dateWithTimeIntervalSince1970
import platform.Foundation.localTimeZone
import platform.Foundation.secondsFromGMT
import platform.Foundation.timeIntervalSince1970

actual fun currentTimeMillis(): Long = (NSDate().timeIntervalSince1970 * 1000).toLong()

// `secondsFromGMT` is the offset *right now*, so it already accounts for daylight saving —
// matching the Android actual, which asks for the offset at the current instant.
actual fun currentUtcOffsetMillis(): Long =
    NSTimeZone.localTimeZone.secondsFromGMT.toLong() * 1000L

actual fun utcOffsetMillisAt(epochMs: Long): Long =
    NSTimeZone.localTimeZone.secondsFromGMTForDate(
        NSDate.dateWithTimeIntervalSince1970(epochMs / 1000.0),
    ) * 1000L
