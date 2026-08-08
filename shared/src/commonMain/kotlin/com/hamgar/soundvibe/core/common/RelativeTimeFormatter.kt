package com.hamgar.soundvibe.core.common

fun formatRelativeTime(epochMs: Long, nowEpochMs: Long = currentTimeMillis()): String {
    val minutes = (nowEpochMs - epochMs).coerceAtLeast(0) / 60_000
    return when {
        minutes < 1 -> "just now"
        minutes < 60 -> "${minutes}m ago"
        minutes < 24 * 60 -> "${minutes / 60}h ago"
        else -> "${minutes / (24 * 60)}d ago"
    }
}
