package com.hamgar.soundvibe.domain.model

/**
 * The window a stats view covers, and — since the chart breaks that window down — the size of
 * its columns too: [DAILY] is today by 4-hour blocks, [WEEKLY] the last 7 days by day, and
 * [MONTHLY] the last 30 days in 5-day blocks.
 */
enum class StatsPeriod { DAILY, WEEKLY, MONTHLY }

data class SongPlayStats(
    val song: Song,
    val playCount: Int,
    val shareOfTotal: Float,
    val trendDelta: Int,
)

/** One column of the chart. [label] is already display-ready — a weekday letter, an hour, or
 *  a days-ago count depending on the period. */
data class PlayBucket(
    val label: String,
    val playCount: Int,
)

data class ListeningStatsSummary(
    val period: StatsPeriod,
    val totalPlays: Int,
    val totalListeningMs: Long,
    val ranked: List<SongPlayStats>,
    /** Oldest first, so the chart reads left to right. */
    val buckets: List<PlayBucket> = emptyList(),
)
