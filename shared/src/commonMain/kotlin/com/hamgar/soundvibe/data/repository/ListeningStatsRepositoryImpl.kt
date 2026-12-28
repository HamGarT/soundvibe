package com.hamgar.soundvibe.data.repository

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import app.cash.sqldelight.coroutines.mapToOneOrNull
import com.hamgar.soundvibe.core.common.currentTimeMillis
import com.hamgar.soundvibe.core.common.currentUtcOffsetMillis
import com.hamgar.soundvibe.data.local.database.LifetimeListeningQueries
import com.hamgar.soundvibe.data.local.database.PlayEventQueries
import com.hamgar.soundvibe.data.local.database.SongSkipEventQueries
import com.hamgar.soundvibe.domain.model.ListeningStatsSummary
import com.hamgar.soundvibe.domain.model.InsightHistory
import com.hamgar.soundvibe.domain.model.InsightPlay
import com.hamgar.soundvibe.domain.model.InsightSongHistory
import com.hamgar.soundvibe.domain.model.InsightSkip
import com.hamgar.soundvibe.domain.model.PlayBucket
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.model.SongPlayStats
import com.hamgar.soundvibe.domain.model.isOnline
import com.hamgar.soundvibe.domain.model.StatsPeriod
import com.hamgar.soundvibe.domain.repository.ListeningStatsRepository
import com.hamgar.soundvibe.domain.repository.MusicLibraryRepository
import com.hamgar.soundvibe.domain.repository.OnlineTrackRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

private data class PlayEvent(val songId: String, val playedAtEpochMs: Long)

private const val HOUR_MS = 60L * 60 * 1000
private const val DAY_MS = 24 * HOUR_MS

/**
 * The stats screen reads 90 days. Its longest view is 30 days and trend deltas
 * also need the period before that.
 */
private const val STATS_WINDOW_MS = 90 * DAY_MS

/** A chart column, in *local* millis. */
private data class BucketWindow(val startMs: Long, val endMs: Long, val label: String)

/**
 * Play history, persisted in SQLite.
 *
 * Reads pull the whole retained window into memory and slice it there rather than pushing
 * the bucketing into SQL: the window is a few thousand rows at most, and the local-day
 * arithmetic the buckets need (see [bucketWindows]) has no clean SQLite equivalent without
 * baking a timezone offset into the query.
 *
 * One read therefore covers two windows: the period being shown and the equivalent stretch
 * before it, which is where the trend deltas come from.
 */
class ListeningStatsRepositoryImpl(
    private val musicLibraryRepository: MusicLibraryRepository,
    private val onlineTrackRepository: OnlineTrackRepository,
    private val queries: PlayEventQueries,
    private val lifetimeQueries: LifetimeListeningQueries,
    private val skipQueries: SongSkipEventQueries,
) : ListeningStatsRepository {

    /**
     * Everything the stats can name: the device's files plus the internet tracks the user kept
     * or played.
     *
     * The two never collide — an online id is prefixed and a file's is not — so a plain
     * concatenation is enough. Without the second half a track that was played from search,
     * or added to a crate, would be counted in the totals and then dropped from every ranked
     * list for want of a row to render, which is exactly the "played but nowhere" gap this
     * table was added to close.
     */
    private val allSongs: Flow<List<Song>> =
        combine(musicLibraryRepository.songs, onlineTrackRepository.tracks) { local, online ->
            local + online
        }

    override suspend fun loadInsightHistory(nowEpochMs: Long, playingSong: Song?): InsightHistory {
        val songs = allSongs.first().associateBy(Song::id)
        return withContext(Dispatchers.Default) {
            queries.transactionWithResult {
                val plays = queries.selectSince(nowEpochMs - 7 * DAY_MS).executeAsList()
                    .mapNotNull { event ->
                        val song = playingSong?.takeIf { it.id == event.songId } ?: songs[event.songId]
                        song?.let { InsightPlay(it, event.playedAtEpochMs) }
                    }
                val recentSongs = plays.asSequence()
                    .filter { it.playedAtEpochMs >= nowEpochMs - 2 * DAY_MS }
                    .map(InsightPlay::song)
                val candidates = (recentSongs + listOfNotNull(playingSong)).distinctBy(Song::id)
                val completeSince = if (queries.selectHistoryGap().executeAsOneOrNull() == null) {
                    queries.selectOldestTimestamp().executeAsOneOrNull()
                } else null
                val histories = candidates.map { song ->
                    InsightSongHistory(
                        song,
                        queries.selectLatestForInsight(song.id, nowEpochMs).executeAsList(),
                        completeSince?.let { queries.selectFirstForInsight(song.id, nowEpochMs).executeAsOneOrNull() },
                    )
                }
                val skips = skipQueries.selectSince(nowEpochMs - 2 * DAY_MS).executeAsList()
                    .mapNotNull { event -> songs[event.songId]?.let { InsightSkip(it, event.skippedAtEpochMs) } }
                InsightHistory(plays, histories.toList(), completeSince, skips)
            }
        }
    }

    override suspend fun recordSkip(song: Song, skippedAtEpochMs: Long) {
        if (song.isOnline) onlineTrackRepository.save(song)
        withContext(Dispatchers.Default) {
            skipQueries.transaction {
                skipQueries.insert(song.id, skippedAtEpochMs)
                skipQueries.deleteOlderThan(skippedAtEpochMs - 7 * DAY_MS)
            }
        }
    }

    // `get()` rather than a stored value so the stats cutoff is evaluated when a collector
    // subscribes, not once when the singleton is built — otherwise a long-running process
    // would keep querying against the boundary as it stood at app start.
    private val events: Flow<List<PlayEvent>>
        get() = queries.selectSince(currentTimeMillis() - STATS_WINDOW_MS)
            .asFlow()
            .mapToList(Dispatchers.Default)
            .map { rows -> rows.map { PlayEvent(it.songId, it.playedAtEpochMs) } }

    override fun observeStats(period: StatsPeriod): Flow<ListeningStatsSummary> =
        combine(events, allSongs) { log, songs ->
            val offset = currentUtcOffsetMillis()
            val nowLocalMs = currentTimeMillis() + offset
            val buckets = period.bucketWindows(nowLocalMs = nowLocalMs)

            // The window is exactly what the chart spans, so the headline totals and the
            // ranked list can never disagree with the bars above them.
            val windowStart = buckets.first().startMs
            val windowEnd = buckets.last().endMs
            val inWindow = log.filter { (it.playedAtEpochMs + offset) in windowStart until windowEnd }

            val totalPlays = inWindow.size
            val countsBySong = inWindow.groupingBy { it.songId }.eachCount()

            /*
             * The same stretch of the previous period, for the trend deltas.
             *
             * Shifted back by the window's full length — a day, a week, a month — but only as
             * long as the current window has actually *run*. The windows all end at the end of
             * today, so at 9am the weekly one is six days and nine hours old, not seven days;
             * comparing that against a full previous week would show almost every track down,
             * every morning, and recover over the day. Matching the elapsed stretch compares
             * like with like at any hour.
             *
             * The 90-day stats window is what makes this available: the monthly view
             * reaches 60 days back.
             */
            val windowLength = windowEnd - windowStart
            val elapsed = (nowLocalMs - windowStart).coerceIn(0, windowLength)
            val previousStart = windowStart - windowLength
            val previousCounts = log
                .filter { (it.playedAtEpochMs + offset) in previousStart until previousStart + elapsed }
                .groupingBy { it.songId }
                .eachCount()

            // Ranked by plays, so the first entry is the leader every other bar is drawn
            // against. `1` rather than 0 as the floor: an empty window has no rows to divide.
            val leaderPlays = countsBySong.values.maxOrNull() ?: 1

            val ranked = countsBySong.entries
                .sortedByDescending { it.value }
                .mapNotNull { (songId, count) ->
                    val song = songs.find { it.id == songId } ?: return@mapNotNull null
                    SongPlayStats(
                        song = song,
                        playCount = count,
                        shareOfLeader = count.toFloat() / leaderPlays,
                        trendDelta = count - (previousCounts[songId] ?: 0),
                    )
                }

            ListeningStatsSummary(
                period = period,
                totalPlays = totalPlays,
                totalListeningMs = inWindow.sumOf { event ->
                    songs.find { it.id == event.songId }?.durationMs ?: 0L
                },
                ranked = ranked,
                buckets = buckets.map { bucket ->
                    PlayBucket(
                        label = bucket.label,
                        playCount = inWindow.count {
                            (it.playedAtEpochMs + offset) in bucket.startMs until bucket.endMs
                        },
                    )
                },
            )
        }

    /**
     * Derived from the same event log the rankings use rather than a dedicated query — the
     * loaded stats window is bounded, and a few thousand rows is nothing to
     * walk in memory.
     */
    override fun observeRecentlyPlayed(limit: Int): Flow<List<Song>> =
        combine(events, allSongs) { log, songs ->
            val byId = songs.associateBy(Song::id)
            log.asReversed()
                // The log arrives oldest-first, so reversing puts the newest play of each
                // track ahead of its older ones and distinctBy keeps that one.
                .distinctBy { it.songId }
                // Resolve *before* taking, so tracks deleted from the device since they were
                // played do not eat into the count and leave the section short.
                .mapNotNull { byId[it.songId] }
                .take(limit)
        }

    override suspend fun recordPlay(song: Song, playedAtEpochMs: Long) {
        // Priced now, from the Song that is actually playing — while the file is still in the
        // library or the resolved stream is the real length — because the accumulator has to
        // be told how long this play was worth, and a file deleted next week would make it
        // unknowable.
        val durationMs = song.durationMs

        // An online track has no library to be looked up in again once the screen that found
        // it closes, so this play is what makes it durable: the snapshot the ranked lists
        // resolve against (see allSongs above) is written here, next to the event that names
        // it. A local file is already on the device and needs no copy.
        if (song.isOnline) onlineTrackRepository.save(song)

        withContext(Dispatchers.Default) {
            queries.transaction {
                queries.insert(songId = song.id, playedAtEpochMs = playedAtEpochMs)
                // Keep the lifetime accumulator in the same transaction as the play.
                lifetimeQueries.add(durationMs)
            }
        }
    }

    /**
     * Everything ever played, as far as anything here can still know.
     *
     * The larger of two figures, which needs no migration flag to get right:
     *
     * - the accumulator, which is exact but only counts plays recorded since it existed;
     * - the total recomputed from the retained 90 days, which is all an install upgrading
     *   into this feature can still account for.
     *
     * On a fresh install the accumulator is a superset of the window and wins immediately. On
     * an upgrade the window wins until the accumulator overtakes it, roughly 90 days later.
     * They also disagree in one lasting way, and the max resolves that correctly too: the
     * window cannot price a play whose file has since been deleted, while the accumulator
     * priced it at the time.
     */
    override fun observeAllTimeListeningMs(): Flow<Long> = combine(
        lifetimeQueries.select().asFlow().mapToOneOrNull(Dispatchers.Default),
        events,
        allSongs,
    ) { stored, log, songs ->
        val recomputed = log.sumOf { event ->
            songs.find { it.id == event.songId }?.durationMs ?: 0L
        }
        maxOf(stored?.totalMs ?: 0L, recomputed)
    }
}

/**
 * Chart columns for the period, oldest first, in local millis.
 *
 * All of it is integer arithmetic on local millis: dividing by [DAY_MS] floors to local
 * midnight, which is the only calendar operation needed. Timestamps are shifted into local
 * time by the caller before comparison.
 */
private fun StatsPeriod.bucketWindows(nowLocalMs: Long): List<BucketWindow> {
    val todayStart = (nowLocalMs / DAY_MS) * DAY_MS

    return when (this) {
        // Today so far, in 4-hour blocks labelled by hour of day.
        StatsPeriod.DAILY -> List(6) { index ->
            val start = todayStart + index * 4 * HOUR_MS
            BucketWindow(
                startMs = start,
                endMs = start + 4 * HOUR_MS,
                label = (index * 4).toString().padStart(2, '0'),
            )
        }

        // The last 7 days ending today, one column per day.
        StatsPeriod.WEEKLY -> List(7) { index ->
            val start = todayStart - (6 - index) * DAY_MS
            BucketWindow(
                startMs = start,
                endMs = start + DAY_MS,
                label = weekdayInitial(start / DAY_MS),
            )
        }

        // The last 30 days in 5-day blocks, labelled by how many days back the block starts.
        StatsPeriod.MONTHLY -> List(6) { index ->
            val daysAgo = 25 - index * 5
            val start = todayStart - daysAgo * DAY_MS
            BucketWindow(
                startMs = start,
                endMs = start + 5 * DAY_MS,
                label = daysAgo.toString(),
            )
        }
    }
}

/**
 * Weekday letter for a local epoch-day number.
 *
 * Epoch day 0 (1970-01-01) was a Thursday, so shifting by 3 puts Monday at index 0.
 */
private fun weekdayInitial(epochDay: Long): String {
    val index = ((epochDay + 3) % 7 + 7) % 7
    return listOf("M", "T", "W", "T", "F", "S", "S")[index.toInt()]
}
