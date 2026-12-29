package com.hamgar.soundvibe.domain.usecase.ai

import com.hamgar.soundvibe.domain.model.AudioFormat
import com.hamgar.soundvibe.domain.model.InsightHistory
import com.hamgar.soundvibe.domain.model.InsightLanguage
import com.hamgar.soundvibe.domain.model.InsightPlay
import com.hamgar.soundvibe.domain.model.InsightRepeatHistory
import com.hamgar.soundvibe.domain.model.InsightSongHistory
import com.hamgar.soundvibe.domain.model.InsightSkip
import com.hamgar.soundvibe.domain.model.InsightType
import com.hamgar.soundvibe.domain.model.Song
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNull

class InsightSelectorTest {
    private val song = Song("id", "uri", "Title", "Artist", "", 180_000, AudioFormat.MP3, 0)
    private val midnight = 20_000L * INSIGHT_DAY_MS
    private val hour = 3_600_000L

    @Test
    fun timeOfDayUsesThePlayTimeAndItsOwnOffset() {
        val now = midnight + 12 * hour
        val play = midnight + 3 * hour + 17 * 60_000
        val selector = InsightSelector(now) { if (it < midnight + 5 * hour) hour else 0L }
        val insight = checkNotNull(selector.select(InsightHistory(listOf(InsightPlay(song, play))), null, selector.week))
        assertEquals(InsightType.TIME_OF_DAY, insight.type)
        assertContains(insight.facts, "04:17")
    }

    @Test
    fun spanishFallbackKeepsTheSongTitleAndRecordedTime() {
        val selector = InsightSelector(midnight + 12 * hour, InsightLanguage.SPANISH) { 0 }
        val history = InsightHistory(listOf(InsightPlay(song, midnight + 3 * hour)))
        val insight = checkNotNull(selector.select(history, null, selector.week))
        assertEquals("Hoy escuchaste \"Title\" a las 03:00.", insight.fallback)
    }

    @Test
    fun timeOfDayExcludesYesterdayFiveAmAndFuturePlays() {
        val selector = InsightSelector(midnight + 12 * hour) { 0 }
        val plays = listOf(midnight - hour, midnight + 5 * hour, midnight + INSIGHT_DAY_MS + hour)
        assertNull(selector.select(InsightHistory(plays.map { InsightPlay(song, it) }), null, selector.week))
    }

    @Test
    fun comebackTakesPriorityAndUsesTheGapBetweenPlays() {
        val play = midnight + hour
        val history = InsightHistory(
            listOf(InsightPlay(song, play)),
            listOf(InsightSongHistory(song, listOf(play, play - 30 * INSIGHT_DAY_MS))),
        )
        val selector = InsightSelector(midnight + 12 * hour) { 0 }
        val insight = checkNotNull(selector.select(history, null, selector.week))
        assertEquals(InsightType.COMEBACK, insight.type)
        assertContains(insight.facts, "30 days")
    }

    @Test
    fun comebackCanUseTheCurrentSongButNeedsAnActualEarlierPlay() {
        val now = midnight + 12 * hour
        val selector = InsightSelector(now) { 0 }
        fun history(previous: List<Long>) = InsightHistory(emptyList(), listOf(InsightSongHistory(song, previous)))
        val longAgo = history(listOf(now - 91 * INSIGHT_DAY_MS))
        assertEquals(InsightType.COMEBACK, selector.select(longAgo, song)?.type)
        assertNull(selector.select(longAgo, null))
        assertNull(selector.select(history(listOf(now - 29 * INSIGHT_DAY_MS)), song))
        assertNull(selector.select(history(emptyList()), song))
    }

    @Test
    fun activeComebackStartedBeforeMidnightUsesThePriorPlay() {
        val start = midnight - 2_000
        val selector = InsightSelector(midnight + 2_000) { 0 }
        val history = InsightHistory(
            emptyList(), listOf(InsightSongHistory(song, listOf(start, start - 30 * INSIGHT_DAY_MS))),
        )
        assertEquals(InsightType.COMEBACK, selector.select(history, song, playingSince = start)?.type)
        assertNull(selector.select(history, null))
    }

    @Test
    fun firstPlayNeedsSevenDaysOfCompleteHistoryAndNoEarlierPlay() {
        val now = midnight + 12 * hour
        val first = midnight + hour
        val selector = InsightSelector(now) { 0 }
        val history = InsightHistory(
            emptyList(), listOf(InsightSongHistory(song, listOf(first + hour, first), first)),
            completeHistorySinceEpochMs = now - 7 * INSIGHT_DAY_MS,
        )
        assertEquals(InsightType.FIRST_PLAY, selector.select(history, null)?.type)
        assertNull(selector.select(history.copy(completeHistorySinceEpochMs = null), null))
        assertNull(selector.select(history.copy(completeHistorySinceEpochMs = now - 7 * INSIGHT_DAY_MS + 1), null))
        assertNull(selector.select(history.copy(songs = listOf(
            InsightSongHistory(song, listOf(first, first - INSIGHT_DAY_MS), first - INSIGHT_DAY_MS),
        )), song))
    }

    @Test
    fun firstPlayCanUseTheCurrentSongBeforeItsPlayIsSaved() {
        val now = midnight + 12 * hour
        val selector = InsightSelector(now) { 0 }
        val history = InsightHistory(
            emptyList(), listOf(InsightSongHistory(song, emptyList())), now - 8 * INSIGHT_DAY_MS,
        )
        assertEquals(InsightType.FIRST_PLAY, selector.select(history, song)?.type)
        assertNull(selector.select(history, null))
    }

    @Test
    fun weeklyRecapRanksSongAndArtistSeparatelyAndTakesPriority() {
        val now = midnight + 12 * hour
        val selector = InsightSelector(now) { 0 }
        val albumTrack = song.copy(id = "other-one", title = "Other one", artist = "Another Artist")
        val otherTrack = albumTrack.copy(id = "other-two", title = "Other two", artist = "another artist")
        val plays = List(3) { InsightPlay(song, midnight + hour) } +
            List(2) { InsightPlay(albumTrack, now - 7 * INSIGHT_DAY_MS) } +
            List(2) { InsightPlay(otherTrack, midnight) } +
            List(5) { InsightPlay(albumTrack, now - 7 * INSIGHT_DAY_MS - 1) }
        val history = InsightHistory(plays)
        val recap = checkNotNull(selector.select(history, null))
        assertEquals(InsightType.WEEKLY_RECAP, recap.type)
        assertEquals(song, recap.song)
        assertContains(recap.facts, "\"Title\" (3 plays)")
        assertContains(recap.facts, "another artist (4 plays)")
        assertEquals(InsightType.TIME_OF_DAY, selector.select(history, null, selector.week)?.type)
    }

    @Test
    fun recapWeekStartsOnMondayInLocalTime() {
        val monday = 4L * INSIGHT_DAY_MS
        val offset = -5 * hour
        val localMonday = InsightSelector(monday - offset) { offset }
        val localSunday = InsightSelector(monday - offset - 1) { offset }
        assertEquals(localSunday.week + 1, localMonday.week)
    }

    @Test
    fun skipsCountOnlyTodayForEachSongAndTakePriorityOverTimeOfDay() {
        val selector = InsightSelector(midnight + 12 * hour) { 0 }
        val other = song.copy(id = "other")
        val today = midnight + hour
        val events = listOf(
            InsightSkip(song, today), InsightSkip(song, today + 1), InsightSkip(song, today + 2),
            InsightSkip(song, midnight - 1), InsightSkip(song, midnight + 13 * hour),
            InsightSkip(other, today), InsightSkip(other, today + 1),
        )
        val history = InsightHistory(listOf(InsightPlay(song, today)), skips = events)
        val insight = checkNotNull(selector.select(history, null, selector.week))
        assertEquals(InsightType.SKIPS, insight.type)
        assertContains(insight.facts, "3 times today")
        assertEquals(InsightType.TIME_OF_DAY, selector.select(history.copy(skips = events.drop(1)), null, selector.week)?.type)
    }

    @Test
    fun lastSpecialTypeIsSkippedEvenForAnotherSongOnAnotherDay() {
        val selector = InsightSelector(midnight + 12 * hour) { 0 }
        val lastSong = song.copy(id = "previous")
        val play = midnight + hour
        val history = InsightHistory(
            listOf(InsightPlay(song, play)),
            listOf(InsightSongHistory(song, listOf(play, play - 30 * INSIGHT_DAY_MS))),
        )
        val repeats = InsightRepeatHistory().record(InsightType.COMEBACK, lastSong.id, selector.today - 1)

        val next = selector.select(history, null, selector.week, repeatHistory = repeats)

        assertEquals(InsightType.TIME_OF_DAY, next?.type)
    }

    @Test
    fun usedPairIsSkippedBeforePickingTheBestSongForTheType() {
        val selector = InsightSelector(midnight + 12 * hour) { 0 }
        val other = song.copy(id = "other")
        val history = InsightHistory(
            listOf(InsightPlay(song, midnight + 3 * hour), InsightPlay(other, midnight + hour)),
        )
        val repeats = InsightRepeatHistory()
            .record(InsightType.TIME_OF_DAY, song.id, selector.today)
            .record(InsightType.SKIPS, song.id, selector.today)

        val next = selector.select(history, null, selector.week, repeatHistory = repeats)
        assertEquals(InsightType.TIME_OF_DAY, next?.type)
        assertEquals(other.id, next?.song?.id)

        val allUsed = repeats.record(InsightType.TIME_OF_DAY, other.id, selector.today)
            .record(InsightType.FIRST_PLAY, song.id, selector.today)
        assertNull(selector.select(history, null, selector.week, repeatHistory = allUsed))
    }

    @Test
    fun pairsAreTypeSpecificAndExpireAtLocalMidnight() {
        val offset = -5 * hour
        val selector = InsightSelector(midnight - offset + 3 * hour) { offset }
        val history = InsightHistory(listOf(InsightPlay(song, midnight - offset + hour)))
        val lastDay = InsightRepeatHistory()
            .record(InsightType.TIME_OF_DAY, song.id, selector.today - 1)
            .record(InsightType.SKIPS, song.id, selector.today - 1)
        val today = lastDay.record(InsightType.COMEBACK, song.id, selector.today)

        assertEquals(InsightType.TIME_OF_DAY, selector.select(history, null, selector.week, repeatHistory = lastDay)?.type)
        assertEquals(InsightType.TIME_OF_DAY, selector.select(history, null, selector.week, repeatHistory = today)?.type)
    }

    @Test
    fun recentRegularPickDefersRecapWithoutPromotingTheRunnerUp() {
        val selector = InsightSelector(midnight + 12 * hour) { 0 }
        val other = song.copy(id = "other", title = "Another song")
        val history = InsightHistory(
            List(2) { InsightPlay(song, midnight + 3 * hour) } + InsightPlay(other, midnight + hour),
        )
        val repeats = InsightRepeatHistory().record(null, song.id, selector.today)

        val next = selector.select(history, null, repeatHistory = repeats) { it.id !in repeats.recentSongIds }

        assertEquals(InsightType.TIME_OF_DAY, next?.type)
        assertEquals(other.id, next?.song?.id)
        assertEquals(song.id, selector.select(history, null)?.song?.id)
    }

    @Test
    fun recentSongsRotateAcrossTypesAndKeepTheSpecialRules() {
        val day = midnight / INSIGHT_DAY_MS
        val history = InsightRepeatHistory()
            .record(null, "old", day)
            .record(null, "next", day)
            .record(null, "middle", day)
            .record(InsightType.SKIPS, song.id, day)
            .record(null, "next", day + 1)
            .record(null, "new", day + 1)

        assertEquals(listOf("new", "next", song.id, "middle"), history.recentSongIds)
        assertEquals(InsightType.SKIPS, history.lastSpecialType)
        assertEquals(day, history.pairDay)
        assertEquals(false, history.canUse(InsightType.SKIPS, "new", day + 1))
    }

    @Test
    fun oldRepeatHistoryLoadsWithoutRecentSongIds() {
        val stored = """{"lastSpecialType":"SKIPS","pairDay":42,"usedPairs":[{"type":"SKIPS","songId":"id"}]}"""
        val restored = Json.decodeFromString(InsightRepeatHistory.serializer(), stored)

        assertEquals(emptyList(), restored.recentSongIds)
        assertEquals(InsightType.SKIPS, restored.lastSpecialType)
        assertEquals(42L, restored.pairDay)
    }

    @Test
    fun repeatHistorySurvivesPreferenceSerialization() {
        val history = InsightRepeatHistory()
            .record(InsightType.FIRST_PLAY, "content://music/id:42", midnight / INSIGHT_DAY_MS)
            .record(InsightType.SKIPS, song.id, midnight / INSIGHT_DAY_MS)

        val encoded = Json.encodeToString(InsightRepeatHistory.serializer(), history)
        val restored = Json.decodeFromString(InsightRepeatHistory.serializer(), encoded)

        assertEquals(history, restored)
    }
}
