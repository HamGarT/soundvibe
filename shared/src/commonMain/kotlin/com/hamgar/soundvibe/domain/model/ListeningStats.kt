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
    /**
     * This track's plays as a fraction of the *leader's* — 1f for the number one itself,
     * 0.91f for a track on 49 plays behind a leader on 54.
     *
     * Deliberately not its share of all plays in the window. A ranking is a comparison
     * between its own rows, and share-of-total collapses as the list grows: across a busy
     * month every bar is a stub, and the chart stops saying anything about who is winning.
     * Measured against the leader, the top bar is always full and the rest read as "how close
     * is this to the top", which is the question the list is asking.
     */
    val shareOfLeader: Float,
    /**
     * Plays this period minus plays in the equivalent stretch of the one before it: +12 means
     * twelve more than last time, -3 three fewer, 0 no change.
     *
     * "Equivalent stretch" matters — see the repository. Today so far is compared against
     * yesterday *up to the same time of day*, never against the whole of yesterday, which
     * would show every track falling for most of the morning.
     */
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
