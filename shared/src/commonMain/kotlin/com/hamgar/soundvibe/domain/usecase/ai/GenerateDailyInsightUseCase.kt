package com.hamgar.soundvibe.domain.usecase.ai

import com.hamgar.soundvibe.data.remote.ai.GeminiInsightService
import com.hamgar.soundvibe.core.common.localDayIndex
import com.hamgar.soundvibe.domain.model.ListeningStatsSummary
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.model.StatsPeriod
import com.hamgar.soundvibe.domain.repository.ListeningStatsRepository
import com.hamgar.soundvibe.domain.repository.SettingsRepository
import com.hamgar.soundvibe.domain.usecase.playback.ObservePlaybackStateUseCase
import kotlinx.coroutines.flow.first
import kotlin.random.Random

class GenerateDailyInsightUseCase(
    private val settingsRepository: SettingsRepository,
    private val listeningStatsRepository: ListeningStatsRepository,
    private val observePlaybackState: ObservePlaybackStateUseCase,
    private val geminiInsightService: GeminiInsightService,
) {
    suspend operator fun invoke(forceNew: Boolean = false): Result<String> {
        val apiKey = settingsRepository.settings.value.geminiApiKey?.trim().orEmpty()
        if (apiKey.isBlank()) return Result.failure(IllegalStateException("Add your Gemini API key in Settings to enable AI insights."))

        val day = localDayIndex()
        val cached = settingsRepository.settings.value
        if (!forceNew && cached.insightRequestDay == day && cached.cachedInsight != null) {
            return Result.success(cached.cachedInsight)
        }
        var claimed = false
        settingsRepository.update { settings ->
            val used = if (settings.insightRequestDay == day) settings.insightRequestCount else 0
            if (settings.geminiApiKey?.trim() != apiKey || used >= DAILY_INSIGHT_LIMIT) settings
            else {
                claimed = true
                settings.copy(insightRequestDay = day, insightRequestCount = used + 1)
            }
        }
        if (!claimed) return Result.failure(IllegalStateException("Today's 24 insight requests are used. Try again tomorrow."))

        val currentSong = observePlaybackState().value.currentSong
        val stats = listeningStatsRepository.observeStats(StatsPeriod.DAILY).first()
        return geminiInsightService.generateDailyInsight(apiKey, buildPrompt(stats, currentSong))
            .onSuccess { message ->
                settingsRepository.update {
                    if (it.geminiApiKey?.trim() == apiKey && it.insightRequestDay == day) {
                        it.copy(cachedInsight = message)
                    } else it
                }
            }
    }

    private fun buildPrompt(stats: ListeningStatsSummary, currentSong: Song?): String {
        val ranking = stats.ranked.take(12).mapIndexed { index, entry ->
            val pos = index + 1
            val trend = when {
                entry.trendDelta > 0 -> "up ${entry.trendDelta}"
                entry.trendDelta < 0 -> "down ${-entry.trendDelta}"
                else -> "steady"
            }
            "#$pos \"${entry.song.title}\" — ${entry.song.artist} (album: ${entry.song.album}) · ${entry.playCount} plays, $trend"
        }.joinToString("\n")

        val nowPlaying = currentSong?.let {
            "RIGHT NOW: \"${it.title}\" — ${it.artist} (album: ${it.album})"
        }

        // Roughly a third of the time, when something is playing, riff on that song alone.
        val friendly = Random.nextInt(100) < 60
        val useNowPlaying = currentSong != null && Random.nextInt(3) == 0
        val angle = if (useNowPlaying) {
            (if (friendly) FRIENDLY_NOW_PLAYING_ANGLES else NOW_PLAYING_ANGLES)
                .let { it[Random.nextInt(it.size)] }
        } else {
            (if (friendly) FRIENDLY_ANGLES else ANGLES)
                .let { it[Random.nextInt(it.size)] }
        }
        val tone = (if (friendly) FRIENDLY_TONES else TONES).let { it[Random.nextInt(it.size)] }

        val subject = buildString {
            if (useNowPlaying) {
                appendLine(nowPlaying)
                if (ranking.isNotBlank()) {
                    appendLine()
                    appendLine("(For context, today's ranking:)")
                    append(ranking)
                }
            } else {
                if (ranking.isNotBlank()) {
                    appendLine("Today's ranking:")
                    appendLine(ranking)
                } else {
                    appendLine("No plays yet.")
                }
                nowPlaying?.let {
                    appendLine()
                    append(it)
                }
            }
        }

        return """
You are a funny friend who knows this person's music taste inside out, not an AI.
Write ONE short, punchy comment about the music below.

Hard rules:
- 8 to 15 words. One sentence. No more.
- Tone: $tone.
- Angle this time: $angle
- Joke about the mood, themes, and vibe of the MUSIC, never about the listener's real feelings or mental state.
- Name specific songs, artists, or song positions when it lands better.
- Be playful, a little mean in a loving way, and unexpected.
- No statistics, no explanations, no setup, no markdown, no quotes around the whole line, no hashtags, no emojis.
- Never say "as an AI" or mention play counts or minutes.

Examples of the feel (do not copy them):
"Damn, Ghost Girl again? Missing someone?"
"Your top 5 looks like a breakup playlist."
"10 different songs, same emotional damage."
"At least your 7th most-played song has some positive energy."

$subject
""".trim()
    }

    companion object {
        const val DAILY_INSIGHT_LIMIT = 24
        val NOW_PLAYING_ANGLES = listOf(
            "Roast or tease the song playing right now by name, and only that song.",
            "Comment on the mood or lyrics of the song playing right now.",
            "Poke fun at the song playing right now as a one-line verdict.",
        )
        val FRIENDLY_NOW_PLAYING_ANGLES = listOf(
            "Say something warm and genuinely complimentary about the song playing right now.",
            "Appreciate the vibe or lyrics of the song playing right now, like a friend who loves it.",
        )
        val ANGLES = listOf(
            "Pick ONE song from anywhere in the ranking and roast or tease it by name.",
            "Comment on a slice of the chart, like #1-5 or #7-10, as a group.",
            "Call out the overall mood pattern across the whole list.",
            "Suggest one specific real song to shake up the vibe, naming the song.",
            "Contrast two different songs in the ranking.",
            "Notice a streak, repeat theme, or oddball outlier in the list.",
        )
        val FRIENDLY_ANGLES = listOf(
            "Compliment a specific song in the ranking and why it's a great pick.",
            "Say something warm about the overall mood of today's list.",
            "Highlight a nice streak or shared taste across a few songs.",
            "Recommend one specific real song that fits this taste, like a thoughtful friend.",
        )
        val TONES = listOf(
            "dry, deadpan wit",
            "affectionate teasing",
            "mock concern for the playlist's vibe",
            "playful roast",
            "casual, knowing sarcasm",
        )
        val FRIENDLY_TONES = listOf(
            "warm and genuine",
            "easygoing and appreciative",
            "sincere, like a friend who gets your taste",
            "light and upbeat",
        )
    }
}
