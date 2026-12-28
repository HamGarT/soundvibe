package com.hamgar.soundvibe

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.hamgar.soundvibe.core.permissions.PermissionController
import com.hamgar.soundvibe.core.common.localDayIndex
import com.hamgar.soundvibe.data.player.PlaybackSessionRecorder
import com.hamgar.soundvibe.data.push.PushRegistrar
import com.hamgar.soundvibe.data.streaming.PresenceAnnouncer
import com.hamgar.soundvibe.domain.usecase.auth.RestoreSessionUseCase
import com.hamgar.soundvibe.domain.usecase.auth.RetryRestoreSessionUseCase
import com.hamgar.soundvibe.domain.usecase.library.ScanLibraryUseCase
import com.hamgar.soundvibe.domain.usecase.playback.RestorePlaybackSessionUseCase
import com.hamgar.soundvibe.domain.repository.SettingsRepository
import com.hamgar.soundvibe.domain.usecase.ai.GenerateDailyInsightUseCase
import kotlinx.coroutines.launch

/**
 * Loads the device library once per process, at app start, and puts the last playback session
 * back where it was.
 *
 * The library is app-wide state — Home's recently-played, the album grid, and the Top songs
 * ranking all read it — but scanning used to be owned solely by
 * [com.hamgar.soundvibe.feature.songs.SongsViewModel], which is not constructed until the
 * Songs screen is opened. So on a cold start every one of those screens saw an empty song
 * list until the user happened to visit Songs. Top songs was the worst affected: its ranking
 * joins persisted play events against the library, so with no library it dropped every row
 * and looked as though the history had been lost.
 *
 * Only scans when access has *already* been granted. Asking for the permission is still the
 * Songs screen's job, so a first launch does not open with a system dialog over an empty app.
 *
 * @param recorder taken purely for its constructor side effect — resolving it starts the
 *   collector that keeps the stored session current. Koin builds singletons lazily, so
 *   something has to ask for it, and app start is when it needs to begin.
 * @param presenceAnnouncer taken for the same reason: it watches playback and tells signaling
 *   what this user is listening to, which has to work whatever screen is open — including none.
 * @param pushRegistrar likewise: it watches auth and keeps this device registered for the
 *   notification that a friend started playing. Nothing on screen ever asks for it, and the
 *   user it matters most to is the one who signs in and then never opens Friends again.
 */
class AppViewModel(
    private val scanLibrary: ScanLibraryUseCase,
    private val permissionController: PermissionController,
    private val restorePlaybackSession: RestorePlaybackSessionUseCase,
    private val restoreSession: RestoreSessionUseCase,
    private val retryRestoreSession: RetryRestoreSessionUseCase,
    private val settingsRepository: SettingsRepository,
    @Suppress("unused") private val recorder: PlaybackSessionRecorder,
    @Suppress("unused") private val presenceAnnouncer: PresenceAnnouncer,
    @Suppress("unused") private val pushRegistrar: PushRegistrar,
) : ViewModel() {

    // Kept in the process-scoped ViewModel so rotation does not replay this screen, while a
    // fresh app process starts with it visible again.
    var showBubbleDiscovery by mutableStateOf(false)
        private set
    var showLaunchInsight by mutableStateOf(false)
        private set
    var initialLibraryScanComplete by mutableStateOf(false)
        private set

    fun dismissBubbleDiscovery() {
        showBubbleDiscovery = false
        showLaunchInsight = false
    }

    init {
        val settings = settingsRepository.settings.value
        val day = localDayIndex()
        val launchInsight = !settings.lastLaunchWasInsight &&
            !settings.geminiApiKey.isNullOrBlank() &&
            (settings.insightRequestDay != day ||
                settings.insightRequestCount < GenerateDailyInsightUseCase.DAILY_INSIGHT_LIMIT)
        showLaunchInsight = launchInsight
        showBubbleDiscovery = !launchInsight
        if (settings.lastLaunchWasInsight != launchInsight) {
            settingsRepository.update { it.copy(lastLaunchWasInsight = launchInsight) }
        }

        // Its own coroutine, ahead of the library scan rather than behind it: reading stored
        // credentials is fast and local, while a scan can take seconds on a full device.
        // Chained after it, AuthState would sit at Unknown long enough for a user who opened
        // Friends immediately to be shown a spinner despite being signed in.
        viewModelScope.launch { restoreSession() }

        viewModelScope.launch {
            if (permissionController.hasAudioLibraryAccess()) {
                scanLibrary()
            }
            initialLibraryScanComplete = true
            // After the scan: the session stores song ids, which are meaningless until the
            // library has been read.
            restorePlaybackSession()
        }
    }

    /**
     * The startup [restoreSession] can fail on a device that was rebooted and opened before
     * being unlocked once — the Keystore is not available yet, not because the session is
     * gone. Redone on foreground (App.kt), so the moment the phone is usable the session comes
     * back instead of forcing a fresh sign-in. Cheap no-op for everyone else.
     */
    fun onForeground() {
        viewModelScope.launch { retryRestoreSession() }
    }
}
