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
    // Most recently featured first, across both regular and special insights.
    val recentSongIds: List<String> = emptyList(),
) {
    fun canUse(type: InsightType, songId: String, day: Long): Boolean =
        type != lastSpecialType && (pairDay != day || InsightSongPair(type, songId) !in usedPairs)

    fun record(type: InsightType?, songId: String, day: Long): InsightRepeatHistory {
        val recent = (listOf(songId) + recentSongIds.filterNot { it == songId }).take(4)
        if (type == null) return copy(recentSongIds = recent)
        val pairs = if (pairDay == day) usedPairs else emptySet()
        return InsightRepeatHistory(type, day, pairs + InsightSongPair(type, songId), recent)
    }
}
