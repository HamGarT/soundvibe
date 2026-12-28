package com.hamgar.soundvibe.core.common

import java.util.TimeZone

actual fun currentTimeMillis(): Long = System.currentTimeMillis()

// Queried at the current instant rather than cached, so the offset is right on either side
// of a daylight-saving change.
actual fun currentUtcOffsetMillis(): Long =
    utcOffsetMillisAt(System.currentTimeMillis())

actual fun utcOffsetMillisAt(epochMs: Long): Long =
    TimeZone.getDefault().getOffset(epochMs).toLong()
