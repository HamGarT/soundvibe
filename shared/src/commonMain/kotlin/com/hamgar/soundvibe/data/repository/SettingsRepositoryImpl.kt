package com.hamgar.soundvibe.data.repository

import com.hamgar.soundvibe.data.local.database.PreferenceQueries
import com.hamgar.soundvibe.domain.model.AccentChoice
import com.hamgar.soundvibe.domain.model.AccentHex
import com.hamgar.soundvibe.domain.model.AppSettings
import com.hamgar.soundvibe.domain.model.DisplayFont
import com.hamgar.soundvibe.domain.model.EqualizerSettings
import com.hamgar.soundvibe.domain.model.GlowLevel
import com.hamgar.soundvibe.domain.model.FilmGrainScope
import com.hamgar.soundvibe.domain.model.GlowStyle
import com.hamgar.soundvibe.domain.model.InsightLanguage
import com.hamgar.soundvibe.domain.model.InsightRepeatHistory
import com.hamgar.soundvibe.domain.model.LyricsProviderOrder
import com.hamgar.soundvibe.domain.model.ShelfGridStyle
import com.hamgar.soundvibe.domain.model.ShelfViewMode
import com.hamgar.soundvibe.domain.model.SleepTimer
import com.hamgar.soundvibe.domain.model.ThemeMode
import com.hamgar.soundvibe.domain.repository.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/* Storage keys. Never rename one without a migration — an unrecognised key is dropped, so a
 * rename silently resets that preference to its default. */
private const val KEY_THEME_MODE = "theme_mode"
private const val KEY_ACCENT = "accent"
private const val KEY_CUSTOM_ACCENT = "custom_accent_hex"
private const val KEY_DISPLAY_FONT = "display_font"
private const val KEY_GLOW = "glow"
private const val KEY_GLOW_STYLE = "glow_style"
private const val KEY_BACKGROUND_IMAGE = "background_image_path"
private const val KEY_BACKGROUND_SCRIM = "background_scrim"
private const val KEY_BACKGROUND_COLOR_HEX = "background_color_hex"
private const val KEY_CROSSFADE = "crossfade_seconds"
private const val KEY_GAPLESS = "gapless_playback"
private const val KEY_SPIN_RECORD = "spin_record"
private const val KEY_TURNTABLE_PLAYER = "turntable_player"
private const val KEY_FILM_GRAIN = "film_grain"
private const val KEY_FILM_GRAIN_STRENGTH = "film_grain_strength"
private const val KEY_FROSTED_GLASS = "frosted_glass"
private const val KEY_FROSTED_GLASS_STRENGTH = "frosted_glass_strength"
private const val KEY_CRATES_VIEW_MODE = "crates_view_mode"
private const val KEY_CRATES_GRID_STYLE = "crates_grid_style"
private const val KEY_ALBUMS_VIEW_MODE = "albums_view_mode"
private const val KEY_ALBUMS_GRID_STYLE = "albums_grid_style"
private const val KEY_UTILITY_ROW = "show_utility_row"
private const val KEY_SLEEP_TIMER = "sleep_timer"
private const val KEY_INCLUDE_VOICE_NOTES = "include_voice_notes"
private const val KEY_EQ_ENABLED = "eq_enabled"
private const val KEY_EQ_GAINS = "eq_gains"
private const val KEY_EQ_PREAMP = "eq_preamp_db"
private const val KEY_EQ_BASS_BOOST = "eq_bass_boost"
private const val KEY_EQ_SPATIAL = "eq_spatial_audio"
private const val KEY_LYRICS_PROVIDER_ORDER = "lyrics_provider_order"
private const val KEY_LYRICS_PREFER_SYNCED = "lyrics_prefer_synced"
private const val KEY_LYRICS_DONT_OVERWRITE = "lyrics_dont_overwrite"
private const val KEY_GEMINI_API_KEY = "gemini_api_key"
private const val KEY_INSIGHT_LANGUAGE = "insight_language"
private const val KEY_INSIGHT_REQUEST_DAY = "insight_request_day"
private const val KEY_INSIGHT_REQUEST_COUNT = "insight_request_count"
private const val KEY_LAST_LAUNCH_WAS_INSIGHT = "last_launch_was_insight"
private const val KEY_CACHED_INSIGHT = "cached_insight"
private const val KEY_LAST_INSIGHT_WAS_SPECIAL = "last_insight_was_special"
private const val KEY_LAST_INSIGHT_RECAP_WEEK = "last_insight_recap_week"
private const val KEY_INSIGHT_REPEAT_HISTORY = "insight_repeat_history"

/** Separates the band gains inside [KEY_EQ_GAINS] — one row, six numbers. */
private const val GAIN_SEPARATOR = ","

/**
 * Preferences, persisted in the app's existing SQLite database.
 *
 * SQLDelight rather than a key-value library because the database, driver and DI wiring are
 * already here — a settings store on Kotlin Multiplatform would otherwise mean a new
 * dependency and an `expect`/`actual` pair for something this table already does.
 *
 * Reads happen once, synchronously, in [init]. That is deliberate: [settings] drives the
 * theme, so loading it asynchronously would paint the default palette for a frame and then
 * snap to the stored one. It is a handful of rows from a local file.
 *
 * Writes go the other way — [update] returns as soon as the in-memory value changes, and the
 * row is written by a collector on [settings]. Collection is sequential, so writes reach the
 * database in the order they were made without needing a lock.
 */
class SettingsRepositoryImpl(
    private val queries: PreferenceQueries,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) : SettingsRepository {

    private val _settings = MutableStateFlow(load())
    override val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    init {
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            // drop(1) skips the value just loaded — persisting it would be a no-op write on
            // every cold start.
            _settings.drop(1).collect { persist(it) }
        }
    }

    override fun update(transform: (AppSettings) -> AppSettings) {
        _settings.update(transform)
    }

    private fun load(): AppSettings {
        val stored = queries.selectAll().executeAsList().associate { it.key to it.value_ }
        val defaults = AppSettings()
        return AppSettings(
            themeMode = stored.enum(KEY_THEME_MODE, defaults.themeMode, ThemeMode.entries),
            accent = stored.enum(KEY_ACCENT, defaults.accent, AccentChoice.entries),
            // Re-validated on the way out, not trusted because it was written by us: the row
            // is plain text in a file on the device, and an unparseable one should fall back
            // to the preset rather than reach the palette.
            customAccentHex = stored[KEY_CUSTOM_ACCENT]?.let(AccentHex::normalize),
            displayFont = if (stored[KEY_DISPLAY_FONT] == "ARCHIVO") DisplayFont.INTER
                else stored.enum(KEY_DISPLAY_FONT, defaults.displayFont, DisplayFont.entries),
            glow = stored.enum(KEY_GLOW, defaults.glow, GlowLevel.entries),
            glowStyle = stored.enum(KEY_GLOW_STYLE, defaults.glowStyle, GlowStyle.entries),
            // Not checked for existence here: this runs on the main thread during startup,
            // and a missing file already degrades to no background because the image request
            // simply fails to load. See `App`.
            backgroundImagePath = stored[KEY_BACKGROUND_IMAGE],
            backgroundScrim = stored[KEY_BACKGROUND_SCRIM]?.toIntOrNull()
                ?.coerceIn(AppSettings.SCRIM_RANGE.first, AppSettings.SCRIM_RANGE.last)
                ?: defaults.backgroundScrim,
            // Re-validated on the way out for the same reason the accent is.
            backgroundColorHex = stored[KEY_BACKGROUND_COLOR_HEX]?.let(AccentHex::normalize),
            crossfadeSeconds = stored[KEY_CROSSFADE]?.toIntOrNull()
                ?.coerceIn(AppSettings.CROSSFADE_RANGE.first, AppSettings.CROSSFADE_RANGE.last)
                ?: defaults.crossfadeSeconds,
            gaplessPlayback = stored[KEY_GAPLESS]?.toBooleanStrictOrNull() ?: defaults.gaplessPlayback,
            spinRecord = stored[KEY_SPIN_RECORD]?.toBooleanStrictOrNull() ?: defaults.spinRecord,
            turntablePlayer = stored[KEY_TURNTABLE_PLAYER]?.toBooleanStrictOrNull() ?: defaults.turntablePlayer,
            filmGrain = stored.enum(KEY_FILM_GRAIN, defaults.filmGrain, FilmGrainScope.entries),
            filmGrainStrength = stored[KEY_FILM_GRAIN_STRENGTH]?.toIntOrNull()
                ?.coerceIn(0, 100) ?: defaults.filmGrainStrength,
            frostedGlass = stored[KEY_FROSTED_GLASS]?.toBooleanStrictOrNull()
                ?: defaults.frostedGlass,
            frostedGlassStrength = stored[KEY_FROSTED_GLASS_STRENGTH]?.toIntOrNull()
                ?.coerceIn(0, 100) ?: defaults.frostedGlassStrength,
            cratesViewMode = stored.enum(KEY_CRATES_VIEW_MODE, defaults.cratesViewMode, ShelfViewMode.entries),
            cratesGridStyle = stored.enum(KEY_CRATES_GRID_STYLE, defaults.cratesGridStyle, ShelfGridStyle.entries),
            albumsViewMode = stored.enum(KEY_ALBUMS_VIEW_MODE, defaults.albumsViewMode, ShelfViewMode.entries),
            albumsGridStyle = stored.enum(KEY_ALBUMS_GRID_STYLE, defaults.albumsGridStyle, ShelfGridStyle.entries),
            showUtilityRow = stored[KEY_UTILITY_ROW]?.toBooleanStrictOrNull() ?: defaults.showUtilityRow,
            sleepTimer = stored.enum(KEY_SLEEP_TIMER, defaults.sleepTimer, SleepTimer.entries),
            includeVoiceNotes = stored[KEY_INCLUDE_VOICE_NOTES]?.toBooleanStrictOrNull()
                ?: defaults.includeVoiceNotes,
            equalizer = stored.equalizer(defaults.equalizer),
            lyricsProviderOrder = stored.enum(
                KEY_LYRICS_PROVIDER_ORDER,
                defaults.lyricsProviderOrder,
                LyricsProviderOrder.entries,
            ),
            lyricsPreferSynced = stored[KEY_LYRICS_PREFER_SYNCED]?.toBooleanStrictOrNull()
                ?: defaults.lyricsPreferSynced,
            lyricsDontOverwrite = stored[KEY_LYRICS_DONT_OVERWRITE]?.toBooleanStrictOrNull()
                ?: defaults.lyricsDontOverwrite,
            geminiApiKey = stored[KEY_GEMINI_API_KEY]?.takeIf { it.isNotBlank() },
            insightLanguage = stored.enum(KEY_INSIGHT_LANGUAGE, defaults.insightLanguage, InsightLanguage.entries),
            insightRequestDay = stored[KEY_INSIGHT_REQUEST_DAY]?.toLongOrNull() ?: -1L,
            insightRequestCount = stored[KEY_INSIGHT_REQUEST_COUNT]?.toIntOrNull()
                ?: if (stored[KEY_INSIGHT_REQUEST_DAY] != null) 1 else 0,
            lastLaunchWasInsight = stored[KEY_LAST_LAUNCH_WAS_INSIGHT]?.toBooleanStrictOrNull()
                ?: defaults.lastLaunchWasInsight,
            cachedInsight = stored[KEY_CACHED_INSIGHT],
            lastInsightWasSpecial = stored[KEY_LAST_INSIGHT_WAS_SPECIAL].toBoolean(),
            lastInsightRecapWeek = stored[KEY_LAST_INSIGHT_RECAP_WEEK]?.toLongOrNull(),
            insightRepeatHistory = stored[KEY_INSIGHT_REPEAT_HISTORY]?.let { value ->
                runCatching { Json.decodeFromString(InsightRepeatHistory.serializer(), value) }.getOrNull()
            } ?: defaults.insightRepeatHistory,
        )
    }

    /**
     * The equaliser, rebuilt from its rows.
     *
     * The preset is not stored and is re-derived from the gains, because it is a label for the
     * curve rather than a value of its own — see [EqualizerSettings.presetMatching]. Storing
     * both would let them disagree, and the row that would then be believed is the wrong one.
     */
    private fun Map<String, String>.equalizer(defaults: EqualizerSettings): EqualizerSettings {
        val gains = this[KEY_EQ_GAINS]
            ?.split(GAIN_SEPARATOR)
            ?.mapNotNull { it.trim().toIntOrNull() }
            ?.let(EqualizerSettings::normalizeGains)
            ?: defaults.gains
        return EqualizerSettings(
            enabled = this[KEY_EQ_ENABLED]?.toBooleanStrictOrNull() ?: defaults.enabled,
            preset = EqualizerSettings.presetMatching(gains),
            gains = gains,
            preampDb = this[KEY_EQ_PREAMP]?.toIntOrNull()
                ?.coerceIn(EqualizerSettings.PREAMP_RANGE.first, EqualizerSettings.PREAMP_RANGE.last)
                ?: defaults.preampDb,
            bassBoost = this[KEY_EQ_BASS_BOOST]?.toBooleanStrictOrNull() ?: defaults.bassBoost,
            spatialAudio = this[KEY_EQ_SPATIAL]?.toBooleanStrictOrNull() ?: defaults.spatialAudio,
        )
    }

    private suspend fun persist(settings: AppSettings) = withContext(Dispatchers.Default) {
        // The whole snapshot rather than the single changed field: an upsert of ten rows is
        // trivial, and it keeps this from having to work out what moved.
        queries.transaction {
            queries.upsert(KEY_THEME_MODE, settings.themeMode.name)
            queries.upsert(KEY_ACCENT, settings.accent.name)
            settings.customAccentHex
                ?.let { queries.upsert(KEY_CUSTOM_ACCENT, it) }
                ?: queries.delete(KEY_CUSTOM_ACCENT)
            queries.upsert(KEY_DISPLAY_FONT, settings.displayFont.name)
            queries.upsert(KEY_GLOW, settings.glow.name)
            queries.upsert(KEY_GLOW_STYLE, settings.glowStyle.name)
            settings.backgroundImagePath
                ?.let { queries.upsert(KEY_BACKGROUND_IMAGE, it) }
                ?: queries.delete(KEY_BACKGROUND_IMAGE)
            queries.upsert(KEY_BACKGROUND_SCRIM, settings.backgroundScrim.toString())
            settings.backgroundColorHex
                ?.let { queries.upsert(KEY_BACKGROUND_COLOR_HEX, it) }
                ?: queries.delete(KEY_BACKGROUND_COLOR_HEX)
            queries.upsert(KEY_CROSSFADE, settings.crossfadeSeconds.toString())
            queries.upsert(KEY_GAPLESS, settings.gaplessPlayback.toString())
            queries.upsert(KEY_SPIN_RECORD, settings.spinRecord.toString())
            queries.upsert(KEY_TURNTABLE_PLAYER, settings.turntablePlayer.toString())
            queries.upsert(KEY_FILM_GRAIN, settings.filmGrain.name)
            queries.upsert(KEY_FILM_GRAIN_STRENGTH, settings.filmGrainStrength.toString())
            queries.upsert(KEY_FROSTED_GLASS, settings.frostedGlass.toString())
            queries.upsert(
                KEY_FROSTED_GLASS_STRENGTH,
                settings.frostedGlassStrength.toString(),
            )
            queries.upsert(KEY_CRATES_VIEW_MODE, settings.cratesViewMode.name)
            queries.upsert(KEY_CRATES_GRID_STYLE, settings.cratesGridStyle.name)
            queries.upsert(KEY_ALBUMS_VIEW_MODE, settings.albumsViewMode.name)
            queries.upsert(KEY_ALBUMS_GRID_STYLE, settings.albumsGridStyle.name)
            queries.upsert(KEY_UTILITY_ROW, settings.showUtilityRow.toString())
            queries.upsert(KEY_SLEEP_TIMER, settings.sleepTimer.name)
            queries.upsert(KEY_INCLUDE_VOICE_NOTES, settings.includeVoiceNotes.toString())
            queries.upsert(KEY_EQ_ENABLED, settings.equalizer.enabled.toString())
            queries.upsert(KEY_EQ_GAINS, settings.equalizer.gains.joinToString(GAIN_SEPARATOR))
            queries.upsert(KEY_EQ_PREAMP, settings.equalizer.preampDb.toString())
            queries.upsert(KEY_EQ_BASS_BOOST, settings.equalizer.bassBoost.toString())
            queries.upsert(KEY_EQ_SPATIAL, settings.equalizer.spatialAudio.toString())
            queries.upsert(KEY_LYRICS_PROVIDER_ORDER, settings.lyricsProviderOrder.name)
            queries.upsert(KEY_LYRICS_PREFER_SYNCED, settings.lyricsPreferSynced.toString())
            queries.upsert(KEY_LYRICS_DONT_OVERWRITE, settings.lyricsDontOverwrite.toString())
            settings.geminiApiKey
                ?.takeIf { it.isNotBlank() }
                ?.let { queries.upsert(KEY_GEMINI_API_KEY, it) }
                ?: queries.delete(KEY_GEMINI_API_KEY)
            queries.upsert(KEY_INSIGHT_LANGUAGE, settings.insightLanguage.name)
            queries.upsert(KEY_INSIGHT_REQUEST_DAY, settings.insightRequestDay.toString())
            queries.upsert(KEY_INSIGHT_REQUEST_COUNT, settings.insightRequestCount.toString())
            queries.upsert(KEY_LAST_LAUNCH_WAS_INSIGHT, settings.lastLaunchWasInsight.toString())
            settings.cachedInsight?.let { queries.upsert(KEY_CACHED_INSIGHT, it) }
                ?: queries.delete(KEY_CACHED_INSIGHT)
            queries.upsert(KEY_LAST_INSIGHT_WAS_SPECIAL, settings.lastInsightWasSpecial.toString())
            settings.lastInsightRecapWeek?.let { queries.upsert(KEY_LAST_INSIGHT_RECAP_WEEK, it.toString()) }
                ?: queries.delete(KEY_LAST_INSIGHT_RECAP_WEEK)
            queries.upsert(
                KEY_INSIGHT_REPEAT_HISTORY,
                Json.encodeToString(InsightRepeatHistory.serializer(), settings.insightRepeatHistory),
            )
        }
    }
}

/**
 * Reads an enum by name, falling back to [default] when the key is absent or holds something
 * no longer in [entries] — a value written by a newer build, or a constant since removed.
 */
private fun <T : Enum<T>> Map<String, String>.enum(key: String, default: T, entries: List<T>): T {
    val stored = this[key] ?: return default
    return entries.firstOrNull { it.name == stored } ?: default
}
