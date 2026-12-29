package com.hamgar.soundvibe.domain.usecase.ai

import com.hamgar.soundvibe.domain.model.InsightHistory
import com.hamgar.soundvibe.domain.model.InsightLanguage
import com.hamgar.soundvibe.domain.model.InsightRepeatHistory
import com.hamgar.soundvibe.domain.model.InsightType
import com.hamgar.soundvibe.domain.model.Song

internal data class SpecialInsight(
    val type: InsightType,
    val song: Song,
    val facts: String,
    val fallback: String,
    val artist: String? = null,
)

private const val MINUTE_MS = 60_000L
private const val HOUR_MS = 60 * MINUTE_MS
internal const val INSIGHT_DAY_MS = 24 * HOUR_MS

internal class InsightSelector(
    private val now: Long,
    private val language: InsightLanguage = InsightLanguage.ENGLISH,
    private val offsetAt: (Long) -> Long,
) {
    val today = localDay(now)
    // Epoch day zero is Thursday. Shift by three so weeks start on local Mondays.
    val week = (today + 3) / 7
    private val spanish = language == InsightLanguage.SPANISH

    private fun localDay(epochMs: Long): Long = (epochMs + offsetAt(epochMs)) / INSIGHT_DAY_MS

    fun select(
        history: InsightHistory,
        playingSong: Song?,
        lastRecapWeek: Long? = null,
        playingSince: Long? = null,
        repeatHistory: InsightRepeatHistory = InsightRepeatHistory(),
        matchesSong: (Song) -> Boolean = { true },
    ): SpecialInsight? {
        fun eligible(type: InsightType): (Song) -> Boolean = { song ->
            matchesSong(song) && repeatHistory.canUse(type, song.id, today)
        }
        val weekly = if (lastRecapWeek == null || lastRecapWeek < week) {
            // Find the real leader before applying rotation, so the recap's ranking stays accurate.
            weeklyRecap(history)?.takeIf { eligible(it.type)(it.song) }
        } else null
        return weekly
            ?: comeback(history, playingSong, playingSince, eligible(InsightType.COMEBACK))
            ?: firstPlay(history, playingSong, playingSince, eligible(InsightType.FIRST_PLAY))
            ?: skips(history, eligible(InsightType.SKIPS))
            ?: timeOfDay(history, eligible(InsightType.TIME_OF_DAY))
    }

    private fun weeklyRecap(history: InsightHistory): SpecialInsight? {
        val plays = history.plays.filter { it.playedAtEpochMs in (now - 7 * INSIGHT_DAY_MS)..now }
        val topSong = plays.filter { it.song.title.isNotBlank() }
            .groupBy { it.song.id }
            .values.maxByOrNull { it.size } ?: return null
        val topArtist = plays.filter { it.song.artist.isNotBlank() }
            .groupBy { it.song.artist.trim().lowercase() }
            .values.maxByOrNull { it.size } ?: return null
        val song = topSong.last().song
        val title = "\"${song.title}\""
        val artist = topArtist.last().song.artist.trim()
        return SpecialInsight(
            InsightType.WEEKLY_RECAP,
            song,
            "Over the last 7 days: top song $title (${topSong.size} plays); top artist $artist (${topArtist.size} plays).",
            if (spanish) "En los últimos 7 días, tu canción más escuchada fue $title y tu artista más escuchado fue $artist."
            else "Your top song over the last 7 days was $title and your top artist was $artist.",
            artist = artist,
        )
    }

    private fun comeback(
        history: InsightHistory,
        playingSong: Song?,
        playingSince: Long?,
        eligible: (Song) -> Boolean,
    ): SpecialInsight? {
        val comeback = history.songs.mapNotNull { entry ->
            val latest = entry.latestPlays.firstOrNull() ?: return@mapNotNull null
            if (entry.song.title.isBlank() || !eligible(entry.song)) return@mapNotNull null
            val isPlaying = entry.song.id == playingSong?.id
            val returnedAt = when {
                isPlaying && playingSince != null && playingSince in latest..now -> playingSince
                isToday(latest) -> latest
                isPlaying && playingSince == null -> now
                else -> return@mapNotNull null
            }
            val prior = if (latest < returnedAt) latest else entry.latestPlays.getOrNull(1) ?: return@mapNotNull null
            val days = (returnedAt - prior) / INSIGHT_DAY_MS
            if (days >= 30) entry.song to days else null
        }.maxByOrNull { it.second } ?: return null
        val (song, days) = comeback
        val title = "\"${song.title}\""
        return SpecialInsight(
            InsightType.COMEBACK,
            song,
            "$title returned after $days days between plays.",
            if (spanish) "Volviste a escuchar $title después de $days días."
            else "You came back to $title after $days days.",
        )
    }

    private fun isToday(epochMs: Long): Boolean = epochMs <= now && localDay(epochMs) == today

    private fun firstPlay(
        history: InsightHistory,
        playingSong: Song?,
        playingSince: Long?,
        eligible: (Song) -> Boolean,
    ): SpecialInsight? {
        val historyStart = history.completeHistorySinceEpochMs ?: return null
        if (now - historyStart < 7 * INSIGHT_DAY_MS) return null
        val entry = history.songs.filter { entry ->
            val first = entry.firstPlayedAtEpochMs
            val isPlaying = entry.song.id == playingSong?.id
            entry.song.title.isNotBlank() && eligible(entry.song) && when {
                first == null -> isPlaying
                isToday(first) -> true
                else -> isPlaying && first == playingSince
            }
        }.maxByOrNull { it.firstPlayedAtEpochMs ?: now } ?: return null
        val title = "\"${entry.song.title}\""
        val playedToday = entry.firstPlayedAtEpochMs?.let(::isToday) == true
        val fallback = when {
            spanish && playedToday -> "Hoy escuchaste $title por primera vez."
            spanish -> "Es la primera vez que escuchas $title."
            playedToday -> "You played $title for the first time today."
            else -> "This is your first play of $title."
        }
        return SpecialInsight(
            InsightType.FIRST_PLAY,
            entry.song,
            if (playedToday) "Your first play of $title was today." else "This is your first play of $title.",
            fallback,
        )
    }

    private fun skips(history: InsightHistory, eligible: (Song) -> Boolean): SpecialInsight? {
        val top = history.skips.filter { it.song.title.isNotBlank() && eligible(it.song) && isToday(it.skippedAtEpochMs) }
            .groupBy { it.song.id }.values.maxByOrNull { it.size } ?: return null
        if (top.size < 3) return null
        val song = top.last().song
        val title = "\"${song.title}\""
        val fact = "You skipped $title ${top.size} times today."
        val fallback = if (spanish) "Hoy saltaste $title ${top.size} veces." else fact
        return SpecialInsight(InsightType.SKIPS, song, fact, fallback)
    }

    private fun timeOfDay(history: InsightHistory, eligible: (Song) -> Boolean): SpecialInsight? {
        val play = history.plays.filter { event ->
            val time = event.playedAtEpochMs
            event.song.title.isNotBlank() && eligible(event.song) && isToday(time) &&
                (time + offsetAt(time)) % INSIGHT_DAY_MS in 0 until 5 * HOUR_MS
        }.maxByOrNull { it.playedAtEpochMs } ?: return null
        val localMinutes = (play.playedAtEpochMs + offsetAt(play.playedAtEpochMs)) % INSIGHT_DAY_MS / MINUTE_MS
        val time = "${(localMinutes / 60).toString().padStart(2, '0')}:${(localMinutes % 60).toString().padStart(2, '0')}"
        val title = "\"${play.song.title}\""
        return SpecialInsight(
            InsightType.TIME_OF_DAY,
            play.song,
            "$title played today at $time local time.",
            if (spanish) "Hoy escuchaste $title a las $time." else "You played $title at $time today.",
        )
    }
}
