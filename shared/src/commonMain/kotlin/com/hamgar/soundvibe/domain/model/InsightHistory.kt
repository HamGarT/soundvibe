package com.hamgar.soundvibe.domain.model

data class InsightPlay(val song: Song, val playedAtEpochMs: Long)
data class InsightSkip(val song: Song, val skippedAtEpochMs: Long)

data class InsightSongHistory(
    val song: Song,
    val latestPlays: List<Long>,
    val firstPlayedAtEpochMs: Long? = null,
)

data class InsightHistory(
    val plays: List<InsightPlay>,
    val songs: List<InsightSongHistory> = emptyList(),
    val completeHistorySinceEpochMs: Long? = null,
    val skips: List<InsightSkip> = emptyList(),
)
