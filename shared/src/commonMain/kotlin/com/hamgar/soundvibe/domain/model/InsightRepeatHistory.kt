package com.hamgar.soundvibe.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class InsightType { TIME_OF_DAY, COMEBACK, FIRST_PLAY, WEEKLY_RECAP, SKIPS }

@Serializable
data class InsightSongPair(val type: InsightType, val songId: String)

@Serializable
data class InsightRepeatHistory(
    val lastSpecialType: InsightType? = null,
    val pairDay: Long = -1,
    val usedPairs: Set<InsightSongPair> = emptySet(),
) {
    fun canUse(type: InsightType, songId: String, day: Long): Boolean =
        type != lastSpecialType && (pairDay != day || InsightSongPair(type, songId) !in usedPairs)

    fun record(type: InsightType, songId: String, day: Long): InsightRepeatHistory {
        val pairs = if (pairDay == day) usedPairs else emptySet()
        return InsightRepeatHistory(type, day, pairs + InsightSongPair(type, songId))
    }
}
