package com.hamgar.soundvibe.core.common

fun formatDuration(durationMs: Long): String {
    val totalSeconds = durationMs / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "$minutes:${seconds.toString().padStart(2, '0')}"
}

/**
 * Coarse listening time for the stats headline — "3.5H", or "42M" below an hour, where a
 * decimal would be noise.
 */
fun formatListeningTime(durationMs: Long): String {
    val totalMinutes = durationMs / 60_000
    if (totalMinutes < 60) return "${totalMinutes}M"
    val hours = totalMinutes / 60
    val tenths = (totalMinutes % 60) * 10 / 60
    return if (tenths == 0L) "${hours}H" else "$hours.${tenths}H"
}
