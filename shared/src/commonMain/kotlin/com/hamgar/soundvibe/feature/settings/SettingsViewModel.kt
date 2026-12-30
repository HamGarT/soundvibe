package com.hamgar.soundvibe.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hamgar.soundvibe.domain.model.AuthState
import com.hamgar.soundvibe.domain.usecase.auth.LogoutUseCase
import com.hamgar.soundvibe.domain.usecase.auth.ObserveAuthStateUseCase
import com.hamgar.soundvibe.core.common.formatStorageSize
import com.hamgar.soundvibe.domain.model.AccentChoice
import com.hamgar.soundvibe.domain.model.AppSettings
import com.hamgar.soundvibe.domain.model.DisplayFont
import com.hamgar.soundvibe.domain.model.GlowLevel
import com.hamgar.soundvibe.domain.model.GlowStyle
import com.hamgar.soundvibe.domain.model.InsightLanguage
import com.hamgar.soundvibe.domain.model.ListeningStatsSummary
import com.hamgar.soundvibe.domain.model.LyricsProviderOrder
import com.hamgar.soundvibe.domain.model.SleepTimer
import com.hamgar.soundvibe.domain.model.StatsPeriod
import com.hamgar.soundvibe.domain.model.ThemeMode
import com.hamgar.soundvibe.domain.usecase.library.ObserveSongsUseCase
import com.hamgar.soundvibe.domain.usecase.library.ScanLibraryUseCase
import com.hamgar.soundvibe.domain.usecase.settings.ObserveSettingsUseCase
import com.hamgar.soundvibe.domain.usecase.settings.UpdateSettingsUseCase
import com.hamgar.soundvibe.domain.usecase.stats.ObserveAllTimeListeningUseCase
import com.hamgar.soundvibe.domain.usecase.stats.ObserveListeningStatsUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val DAYS_IN_WEEK = 7
private const val MS_PER_HOUR = 3_600_000.0
private const val MS_PER_MINUTE = 60_000L

class SettingsViewModel(
    observeSettings: ObserveSettingsUseCase,
    observeSongs: ObserveSongsUseCase,
    observeListeningStats: ObserveListeningStatsUseCase,
    observeAllTimeListening: ObserveAllTimeListeningUseCase,
    private val updateSettings: UpdateSettingsUseCase,
    private val scanLibrary: ScanLibraryUseCase,
    observeAuthState: ObserveAuthStateUseCase,
    private val logout: LogoutUseCase,
) : ViewModel() {

    private val scanState = MutableStateFlow(ScanState.IDLE)

    val uiState: StateFlow<SettingsUiState> = combine(
        observeSettings(),
        observeSongs().map { songs -> formatStorageSize(songs.sumOf { it.sizeBytes }) },
        // Two reads, one card: the week's chart comes from the play log, while the all-time
        // figure comes from a counter that outlives the log's 90-day retention. Combined here
        // rather than passed to the card separately, so the card takes one state object.
        combine(
            observeListeningStats(StatsPeriod.WEEKLY),
            observeAllTimeListening(),
        ) { stats, allTimeMs -> stats.toPlayTime(allTimeMs) },
        scanState,
        // Null unless signed in, which is what hides the whole Account section. Most of the
        // app never needs an account, so Settings must not imply otherwise.
        observeAuthState().map { (it as? AuthState.SignedIn)?.account },
    ) { settings, storage, playTime, scan, account ->
        SettingsUiState(
            settings = settings,
            playTime = playTime,
            storageUsed = storage,
            scanState = scan,
            account = account,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    /**
     * Signs out, revoking the refresh token server-side where possible.
     *
     * No confirmation dialog: nothing is lost by signing out — the library, playlists and
     * stats are all local and stay put — and signing back in is two fields away.
     */
    fun onSignOutClick() {
        viewModelScope.launch { logout() }
    }

    /* ── Appearance ───────────────────────────────────────────────────────── */
    fun onThemeModeSelected(mode: ThemeMode) = edit { it.copy(themeMode = mode) }
    fun onAccentSelected(accent: AccentChoice) = edit { it.copy(accent = accent) }
    fun onDisplayFontSelected(font: DisplayFont) = edit { it.copy(displayFont = font) }
    fun onGlowSelected(level: GlowLevel) = edit { it.copy(glow = level) }
    fun onGlowStyleSelected(style: GlowStyle) = edit { it.copy(glowStyle = style) }

    /* ── Playback ─────────────────────────────────────────────────────────── */
    fun onGaplessToggled() = edit { it.copy(gaplessPlayback = !it.gaplessPlayback) }
    fun onSpinRecordToggled() = edit { it.copy(spinRecord = !it.spinRecord) }
    fun onTurntablePlayerToggled() = edit { it.copy(turntablePlayer = !it.turntablePlayer) }
    fun onUtilityRowToggled() = edit { it.copy(showUtilityRow = !it.showUtilityRow) }

    /* ── Lyrics ───────────────────────────────────────────────────────────── */
    fun onLyricsProviderOrderSelected(order: LyricsProviderOrder) =
        edit { it.copy(lyricsProviderOrder = order) }

    fun onLyricsPreferSyncedToggled() = edit { it.copy(lyricsPreferSynced = !it.lyricsPreferSynced) }

    fun onLyricsDontOverwriteToggled() = edit { it.copy(lyricsDontOverwrite = !it.lyricsDontOverwrite) }

    fun onGeminiApiKeyChanged(value: String) = edit {
        val key = value.takeIf { candidate -> candidate.isNotBlank() }
        if (it.geminiApiKey == key) it
        else it.copy(geminiApiKey = key, lastLaunchWasInsight = false, cachedInsight = null)
    }

    fun onInsightLanguageSelected(language: InsightLanguage) = edit {
        if (it.insightLanguage == language) it
        else it.copy(insightLanguage = language, cachedInsight = null, recentInsights = emptyList())
    }

    /** Takes effect immediately — the library is filtered as it is read, not as it is scanned,
     *  so nothing has to be re-read from the device. */
    fun onIncludeVoiceNotesToggled() = edit { it.copy(includeVoiceNotes = !it.includeVoiceNotes) }
    fun onSleepTimerSelected(timer: SleepTimer) = edit { it.copy(sleepTimer = timer) }

    /** Steps crossfade by [delta], clamped so the stepper cannot leave the valid range. */
    fun onCrossfadeStepped(delta: Int) = edit {
        it.copy(
            crossfadeSeconds = (it.crossfadeSeconds + delta)
                .coerceIn(AppSettings.CROSSFADE_RANGE.first, AppSettings.CROSSFADE_RANGE.last),
        )
    }

    /* ── Library ──────────────────────────────────────────────────────────── */
    fun onRescanClick() {
        // Guarded so repeated taps cannot stack overlapping scans.
        if (scanState.value == ScanState.SCANNING) return
        viewModelScope.launch {
            scanState.value = ScanState.SCANNING
            try {
                scanLibrary()
                scanState.value = ScanState.DONE
            } catch (e: Exception) {
                // The row falls back to its resting label; the scan can simply be retried.
                scanState.value = ScanState.IDLE
                throw e
            }
        }
    }

    private fun edit(transform: (AppSettings) -> AppSettings) = updateSettings(transform)
}

private fun ListeningStatsSummary.toPlayTime(allTimeMs: Long): PlayTimeUiState {
    val hours = totalListeningMs / MS_PER_HOUR
    return PlayTimeUiState(
        weekTotal = "${hours.oneDecimal()} h",
        dailyAverage = formatShortDuration(totalListeningMs / DAYS_IN_WEEK),
        trackCount = totalPlays,
        allTime = formatLifetime(allTimeMs),
        buckets = buckets,
    )
}

/**
 * `"318 h"`, dropping to `"46 m"` below the first hour.
 *
 * Whole hours, no decimal: the week's total is shown to a tenth because a tenth of a week is a
 * meaningful difference, and a tenth of a lifetime is not. Minutes survive only below an hour,
 * where "0 h" would read as though nothing had been counted at all — which, on the first day of
 * a fresh install, is exactly the impression to avoid.
 */
private fun formatLifetime(millis: Long): String {
    val minutes = millis / MS_PER_MINUTE
    val hours = minutes / 60
    return if (hours > 0) "$hours h" else "$minutes m"
}

/**
 * `"1 h 46 m"`, or `"46 m"` once there is no hour to show.
 *
 * Not [com.hamgar.soundvibe.core.common.formatDuration], which renders `m:ss` for a track
 * length — at the scale of a day's listening that would read as an implausible number of
 * minutes.
 */
private fun formatShortDuration(millis: Long): String {
    val totalMinutes = millis / MS_PER_MINUTE
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return if (hours > 0) "$hours h $minutes m" else "$minutes m"
}

/** Kotlin/Native has no `String.format`, so one decimal place is assembled by hand. */
private fun Double.oneDecimal(): String {
    val scaled = (this * 10).toLong()
    return "${scaled / 10}.${scaled % 10}"
}
