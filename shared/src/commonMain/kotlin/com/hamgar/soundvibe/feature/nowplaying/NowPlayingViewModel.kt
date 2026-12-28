package com.hamgar.soundvibe.feature.nowplaying

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hamgar.soundvibe.domain.repository.BroadcastOutcome
import com.hamgar.soundvibe.domain.usecase.social.CanBroadcastUseCase
import com.hamgar.soundvibe.domain.usecase.social.ObserveBroadcastErrorUseCase
import com.hamgar.soundvibe.domain.usecase.social.ObserveBroadcastStateUseCase
import com.hamgar.soundvibe.domain.model.Friend
import com.hamgar.soundvibe.domain.model.OnlineSearchRow
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.model.videoId
import com.hamgar.soundvibe.domain.repository.OnlineMusicRepository
import com.hamgar.soundvibe.domain.model.ShareAudience
import com.hamgar.soundvibe.domain.usecase.social.ObserveAudienceUseCase
import com.hamgar.soundvibe.domain.usecase.social.ObserveAudienceExceptionsUseCase
import com.hamgar.soundvibe.domain.usecase.social.ObserveFriendsUseCase
import com.hamgar.soundvibe.domain.usecase.social.ObserveListenersUseCase
import com.hamgar.soundvibe.domain.usecase.social.RefreshAudienceUseCase
import com.hamgar.soundvibe.domain.usecase.social.RefreshFriendsUseCase
import com.hamgar.soundvibe.domain.usecase.social.SetAudienceUseCase
import com.hamgar.soundvibe.domain.usecase.social.SetFriendCanListenUseCase
import com.hamgar.soundvibe.domain.usecase.social.CanFriendListenUseCase
import com.hamgar.soundvibe.domain.usecase.social.ObserveSharingUseCase
import com.hamgar.soundvibe.domain.usecase.social.SetSharingUseCase
import com.hamgar.soundvibe.core.navigation.NowPlayingTab
import com.hamgar.soundvibe.domain.model.EqBand
import com.hamgar.soundvibe.domain.model.EqPreset
import com.hamgar.soundvibe.domain.model.EqualizerSettings
import com.hamgar.soundvibe.domain.model.MetadataWriteResult
import com.hamgar.soundvibe.domain.model.Playlist
import com.hamgar.soundvibe.domain.model.RepeatMode
import com.hamgar.soundvibe.domain.model.SleepTimer
import com.hamgar.soundvibe.domain.usecase.settings.UpdateSettingsUseCase
import com.hamgar.soundvibe.domain.usecase.library.DeleteSongUseCase
import com.hamgar.soundvibe.domain.usecase.library.UpdateSongMetadataUseCase
import com.hamgar.soundvibe.domain.usecase.playback.StopPlaybackUseCase
import com.hamgar.soundvibe.domain.usecase.settings.ObserveSettingsUseCase
import com.hamgar.soundvibe.domain.usecase.playback.ObservePlaybackStateUseCase
import com.hamgar.soundvibe.domain.usecase.playback.ObserveQueueUseCase
import com.hamgar.soundvibe.domain.usecase.playback.SeekToUseCase
import com.hamgar.soundvibe.domain.usecase.playback.SetPlaybackSpeedUseCase
import com.hamgar.soundvibe.domain.usecase.playback.SetRepeatModeUseCase
import com.hamgar.soundvibe.domain.usecase.playback.SetShuffleUseCase
import com.hamgar.soundvibe.domain.usecase.playback.SkipNextUseCase
import com.hamgar.soundvibe.domain.usecase.playback.SkipPreviousUseCase
import com.hamgar.soundvibe.domain.usecase.playback.SkipToIndexUseCase
import com.hamgar.soundvibe.domain.usecase.playback.TogglePlayPauseUseCase
import com.hamgar.soundvibe.domain.usecase.playback.AddToQueueUseCase
import com.hamgar.soundvibe.domain.usecase.playlist.AddSongToPlaylistUseCase
import com.hamgar.soundvibe.domain.usecase.playlist.CreatePlaylistUseCase
import com.hamgar.soundvibe.domain.usecase.playlist.ObservePlaylistsUseCase
import com.hamgar.soundvibe.domain.usecase.playlist.RemoveSongFromPlaylistUseCase
import com.hamgar.soundvibe.domain.model.LIKED_SONGS_ID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * Owns the turntable screen's transport state — playback + queue, shared by all three
 * tabs (Song, Library, Lyrics) and the queue sheet. The mini player bar uses the
 * lighter-weight [com.hamgar.soundvibe.feature.player.PlayerViewModel] instead, since it
 * only ever needs play/pause.
 */
class NowPlayingViewModel(
    observePlaybackState: ObservePlaybackStateUseCase,
    observeQueue: ObserveQueueUseCase,
    observeSettings: ObserveSettingsUseCase,
    observePlaylists: ObservePlaylistsUseCase,
    private val togglePlayPause: TogglePlayPauseUseCase,
    private val seekTo: SeekToUseCase,
    private val skipNext: SkipNextUseCase,
    private val skipPrevious: SkipPreviousUseCase,
    private val skipToIndex: SkipToIndexUseCase,
    private val setShuffle: SetShuffleUseCase,
    private val setRepeatMode: SetRepeatModeUseCase,
    private val setPlaybackSpeed: SetPlaybackSpeedUseCase,
    private val updateSettings: UpdateSettingsUseCase,
    private val deleteSong: DeleteSongUseCase,
    private val stopPlayback: StopPlaybackUseCase,
    private val updateSongMetadata: UpdateSongMetadataUseCase,
    private val createPlaylist: CreatePlaylistUseCase,
    private val addSongToPlaylist: AddSongToPlaylistUseCase,
    private val removeSongFromPlaylist: RemoveSongFromPlaylistUseCase,
    observeBroadcastState: ObserveBroadcastStateUseCase,
    observeSharing: ObserveSharingUseCase,
    observeListeners: ObserveListenersUseCase,
    observeAudience: ObserveAudienceUseCase,
    observeAudienceExceptions: ObserveAudienceExceptionsUseCase,
    observeFriends: ObserveFriendsUseCase,
    private val refreshAudience: RefreshAudienceUseCase,
    private val refreshFriends: RefreshFriendsUseCase,
    private val setAudience: SetAudienceUseCase,
    private val setFriendCanListen: SetFriendCanListenUseCase,
    private val canFriendListen: CanFriendListenUseCase,
    private val setSharing: SetSharingUseCase,
    canBroadcast: CanBroadcastUseCase,
    observeBroadcastError: ObserveBroadcastErrorUseCase,
    private val onlineMusic: OnlineMusicRepository,
    private val addToQueue: AddToQueueUseCase,
) : ViewModel() {

    private val selectedTab = MutableStateFlow(NowPlayingTab.SONG)
    private val isQueueSheetVisible = MutableStateFlow(false)
    private val _relatedTracks = MutableStateFlow<List<Song>>(emptyList())
    val relatedTracks = _relatedTracks.asStateFlow()
    private val isMoreSheetVisible = MutableStateFlow(false)
    private val isPlaylistPickerVisible = MutableStateFlow(false)
    private val isEqualizerVisible = MutableStateFlow(false)
    private val editState = MutableStateFlow(EditInfoState())

    /** Why sharing could not start, if it could not. Cleared on the next attempt. */
    private val broadcastMessage = MutableStateFlow<String?>(null)

    // Constant for the life of the process: it asks the device whether it has an Opus encoder.
    private val deviceCanBroadcast = canBroadcast()

    /**
     * The tab and the share state, folded together for the same reason [sheets] exists: the
     * outer [combine] has typed overloads only up to five flows.
     */
    private val screenState = combine(
        selectedTab,
        observeBroadcastState(),
        observeSharing(),
        observeListeners(),
        broadcastMessage,
    ) { tab, broadcasting, sharing, listeners, message ->
        ScreenState(tab, broadcasting, sharing, listeners, message)
    }

    private val isAudienceSheetVisible = MutableStateFlow(false)

    /**
     * The audience setting plus the list it applies to.
     *
     * Its own group for the same reason as [sheets]: `combine` is only typed up to five flows.
     * `exceptions` is in here purely so a toggle redraws — the allowed set is derived through
     * [canFriendListen], which is the one place the mode and the exceptions are read together.
     */
    private val audienceState = combine(
        observeAudience(),
        observeAudienceExceptions(),
        observeFriends(),
        isAudienceSheetVisible,
    ) { audience, _, friends, sheetVisible ->
        AudienceState(
            audience = audience,
            friends = friends,
            allowed = friends.filter { canFriendListen(it.id) }.map(Friend::id).toSet(),
            sheetVisible = sheetVisible,
        )
    }

    /**
     * Every sheet's state as one flow.
     *
     * Grouped because `combine` only has typed overloads up to five flows; a sixth silently
     * falls back to the `vararg` form, where the lambda receives `Array<Any>` and every
     * parameter has to be cast by hand. Folding the sheets together keeps the main [combine]
     * at five and keeps its lambda properly typed.
     *
     * The playlists ride along here rather than in the outer combine for the same reason —
     * they exist only to fill the picker, so they belong to the sheet group.
     *
     * The equaliser is one of these even though it is a full-screen panel rather than a sheet:
     * what this group actually holds is "what is open over the player", and that is the
     * question its visibility answers. The editor and the playlists are paired into one flow
     * to keep the `combine` at five and its lambda properly typed.
     */
    private val sheets = combine(
        isQueueSheetVisible,
        isMoreSheetVisible,
        isPlaylistPickerVisible,
        isEqualizerVisible,
        combine(editState, observePlaylists()) { edit, playlists -> edit to playlists },
    ) { queueVisible, moreVisible, pickerVisible, eqVisible, editAndPlaylists ->
        val (edit, playlists) = editAndPlaylists
        SheetState(queueVisible, moreVisible, pickerVisible, eqVisible, edit, playlists)
    }

    val uiState: StateFlow<NowPlayingUiState> = combine(
        observePlaybackState(),
        observeQueue(),
        screenState,
        sheets,
        combine(observeSettings(), audienceState) { settings, audience -> settings to audience },
    ) { playback, queue, screen, sheet, settingsAndAudience ->
        val (settings, audienceState) = settingsAndAudience
        NowPlayingUiState(
            playback = playback,
            queue = queue,
            selectedTab = screen.tab,
            isBroadcasting = screen.broadcasting,
            isSharing = screen.sharing,
            listeners = screen.listeners,
            audience = audienceState.audience,
            isAudienceSheetVisible = audienceState.sheetVisible,
            audienceFriends = audienceState.friends,
            audienceAllowed = audienceState.allowed,
            broadcastMessage = screen.message,
            canBroadcast = deviceCanBroadcast,
            isQueueSheetVisible = sheet.queueVisible,
            isMoreSheetVisible = sheet.moreVisible,
            isEditInfoSheetVisible = sheet.edit.visible,
            isPlaylistPickerVisible = sheet.pickerVisible,
            isEqualizerVisible = sheet.eqVisible,
            equalizer = settings.equalizer,
            playlists = sheet.playlists,
            isSavingMetadata = sheet.edit.saving,
            metadataError = sheet.edit.error,
            hasPickedCover = sheet.edit.cover != null,
            sleepTimer = settings.sleepTimer,
            spinRecord = settings.spinRecord,
            turntablePlayer = settings.turntablePlayer,
            backgroundImagePath = settings.backgroundImagePath,
            backgroundScrim = settings.backgroundScrim,
            backgroundFrostedStrength = if (settings.frostedGlass) settings.frostedGlassStrength else 0,
            showUtilityRow = settings.showUtilityRow,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NowPlayingUiState())

    init {
        viewModelScope.launch {
            combine(isQueueSheetVisible, uiState) { visible, state ->
                state.playback.currentSong.takeIf { visible }
            }.distinctUntilChangedBy { it?.id }.collectLatest { song ->
                _relatedTracks.value = emptyList()
                if (song != null) {
                    val query = song.artist.ifBlank { song.title }
                    _relatedTracks.value = try {
                        val radio = try {
                            song.videoId?.let { onlineMusic.relatedSongs(it) }.orEmpty()
                        } catch (error: CancellationException) {
                            throw error
                        } catch (_: Exception) {
                            emptyList()
                        }
                        val tracks = radio.ifEmpty {
                            onlineMusic.search(query)
                                .filterIsInstance<OnlineSearchRow.Track>()
                                .map(OnlineSearchRow.Track::song)
                        }
                        tracks.filter { it.id != song.id }.distinctBy(Song::id).take(24)
                    } catch (error: CancellationException) {
                        throw error
                    } catch (_: Exception) {
                        emptyList()
                    }
                }
            }
        }
    }

    fun onRelatedTrackAdded(song: Song) = addToQueue(song)

    private data class ScreenState(
        val tab: NowPlayingTab,
        /** Audio actually going out, because somebody is listening. */
        val broadcasting: Boolean,
        /** The user's choice to be visible and joinable. */
        val sharing: Boolean,
        /** Who is tuned in, as reported by signaling. */
        val listeners: List<String>,
        val message: String?,
    )

    private data class AudienceState(
        val audience: ShareAudience,
        val friends: List<Friend>,
        val allowed: Set<String>,
        val sheetVisible: Boolean,
    )

    private data class SheetState(
        val queueVisible: Boolean,
        val moreVisible: Boolean,
        val pickerVisible: Boolean,
        val eqVisible: Boolean,
        val edit: EditInfoState,
        val playlists: List<Playlist>,
    )

    private data class EditInfoState(
        val visible: Boolean = false,
        val saving: Boolean = false,
        val error: String? = null,
        /**
         * The picture chosen for this track, waiting for Save.
         *
         * Held here rather than in the sheet because the sheet is a dumb form: it collects
         * three strings and reports a tap, and bytes picked from the gallery are neither.
         */
        val cover: ByteArray? = null,
    )

    /**
     * Starts or stops sharing what is playing.
     *
     * Deliberately a switch the user throws rather than something that follows playback:
     * encoding and uploading run for as long as it is on, and that is battery and mobile data
     * spent whether or not a friend is listening.
     */
    private fun observeStreamErrors(observeBroadcastError: ObserveBroadcastErrorUseCase) {
        // A stream that drops after connecting reports itself here rather than only flipping
        // the button back to SHARE, which on its own tells the user nothing.
        viewModelScope.launch {
            observeBroadcastError().collect { error ->
                if (error != null) broadcastMessage.value = error
            }
        }
    }

    init {
        observeStreamErrors(observeBroadcastError)
        // The setting lives on the server, so the screen starts out showing core's default
        // until this lands. Failing quietly is right: an audience that could not be read is
        // not a reason to block the player, and the sheet reads it again when opened.
        viewModelScope.launch { runCatching { refreshAudience() } }
    }

    /** Opens the audience sheet, re-reading the setting in case it changed on another device. */
    fun onAudienceClick() {
        isAudienceSheetVisible.value = true
        isMoreSheetVisible.value = false
        viewModelScope.launch {
            runCatching { refreshAudience() }
            // The roster too: it is only loaded by the Friends screen, so opening this from
            // the player without having been there would show an empty picker and read as
            // "you have no friends" rather than "these have not been fetched".
            runCatching { refreshFriends() }
        }
    }

    fun onAudienceDismiss() {
        isAudienceSheetVisible.value = false
    }

    fun onAudienceChange(audience: ShareAudience) {
        // Written through before anything moves on screen: the switch has to show what the
        // server actually thinks, not what was asked for. Getting this backwards on a
        // privacy control would show somebody as blocked while they could still listen.
        viewModelScope.launch { runCatching { setAudience(audience) } }
    }

    fun onAudienceFriendToggle(friend: Friend, canListen: Boolean) {
        viewModelScope.launch { runCatching { setFriendCanListen(friend.id, canListen) } }
    }

    /**
     * Toggles *sharing*, which is no longer the same as broadcasting.
     *
     * The button used to start and stop the audio itself, so switching it on uplinked ~128 kbps
     * for as long as it stayed on — listeners or not, about 58 MB an hour. Now it only says
     * "friends may see me and join". Signaling asks the phone to publish when somebody actually
     * tunes in, and to stop when the last one leaves.
     */
    fun onLiveClick() {
        broadcastMessage.value = null
        val enable = !uiState.value.isSharing

        viewModelScope.launch {
            broadcastMessage.value = when (val outcome = setSharing(enable)) {
                is BroadcastOutcome.Started -> null
                // Friends need to know whose stream it is, so this is the third place an
                // account is required — see AuthReason.Broadcast.
                is BroadcastOutcome.NeedsAccount -> "Sign in from Friends to share what you're playing."
                is BroadcastOutcome.Unsupported -> "This device can't share audio."
                is BroadcastOutcome.Failed -> outcome.message
            }
        }
    }

    fun onTabSelected(tab: NowPlayingTab) {
        selectedTab.value = tab
    }

    fun onTogglePlayPause() = togglePlayPause()
    fun onSeekTo(positionMs: Long) = seekTo(positionMs)
    fun onSkipNext() = skipNext()
    fun onSkipPrevious() = skipPrevious()

    fun onShuffleToggled() {
        setShuffle(!uiState.value.queue.shuffle)
    }

    /**
     * Steps to the next speed and wraps.
     *
     * Cycling because the design gives this one tap target and a value beside it — the same
     * shape as the sleep timer row, and for the same reason. The full list would need a picker
     * the utility row has no room for.
     */
    fun onSpeedClick() {
        setPlaybackSpeed(uiState.value.playback.speed.next())
    }

    fun onRepeatModeCycled() {
        val next = when (uiState.value.queue.repeatMode) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
        setRepeatMode(next)
    }

    fun onQueueClick() {
        isQueueSheetVisible.value = true
    }

    fun onQueueDismiss() {
        isQueueSheetVisible.value = false
    }

    fun onQueueItemSelected(index: Int) {
        skipToIndex(index)
        isQueueSheetVisible.value = false
    }

    fun onMoreClick() {
        isMoreSheetVisible.value = true
    }

    fun onMoreDismiss() {
        isMoreSheetVisible.value = false
    }

    /**
     * Deletes the playing track's file, having already been confirmed in the sheet.
     *
     * Playback moves off it *before* the file goes, so the player is never left holding a
     * handle to something that no longer exists. Skipping forward is the gentler option and
     * only falls back to stopping when the queue has nowhere to go — deleting one track from a
     * queue should not end the listening session.
     *
     * The sheet closes only on success: on Android the delete raises a system consent dialog,
     * and if that is declined nothing has happened and the sheet should still be there.
     */
    fun onDeleteTrack() {
        val song = uiState.value.playback.currentSong ?: return
        viewModelScope.launch {
            if (uiState.value.queue.hasNext) skipNext(recordSkip = false) else stopPlayback()
            if (deleteSong(song)) {
                isMoreSheetVisible.value = false
            }
        }
    }

    /* ── Add to playlist ──────────────────────────────────────────────────── */

    /**
     * Opens the crate picker, closing the overflow sheet behind it — the same handoff
     * [onEditInfoClick] makes, and for the same reason.
     */
    fun onAddToPlaylistClick() {
        if (uiState.value.playback.currentSong == null) return
        isMoreSheetVisible.value = false
        isPlaylistPickerVisible.value = true
    }

    fun onPlaylistPickerDismiss() {
        isPlaylistPickerVisible.value = false
    }

    /**
     * Files the playing track into a crate, or takes it back out.
     *
     * Which way round is decided from the stored list rather than from a flag the sheet
     * passes up, so a crate edited elsewhere while the picker is open still toggles from what
     * it actually contains. The sheet stays open: the picker's whole point is choosing several.
     */
    fun onPlaylistToggled(playlistId: String) {
        val song = uiState.value.playback.currentSong ?: return
        val playlist = uiState.value.playlists.firstOrNull { it.id == playlistId } ?: return
        viewModelScope.launch {
            if (song.id in playlist.songIds) {
                removeSongFromPlaylist(playlistId, song.id)
            } else {
                addSongToPlaylist(playlistId, song)
            }
        }
    }

    fun onLikeToggled() {
        val song = uiState.value.playback.currentSong ?: return
        val wasLiked = uiState.value.isCurrentSongLiked
        viewModelScope.launch {
            if (wasLiked) {
                removeSongFromPlaylist(LIKED_SONGS_ID, song.id)
            } else {
                addSongToPlaylist(LIKED_SONGS_ID, song)
            }
        }
    }

    /**
     * Creates a crate and drops the playing track straight into it.
     *
     * Creating an empty playlist from a picker opened *on a track* would be a dead end — the
     * user would have to tap the row they just made to get the track in. Blank names are the
     * sheet's to reject; by here the name has been trimmed and checked.
     */
    fun onCreatePlaylistWithSong(name: String) {
        val song = uiState.value.playback.currentSong ?: return
        viewModelScope.launch {
            val playlist = createPlaylist(name)
            addSongToPlaylist(playlist.id, song)
        }
    }

    /* ── Ecualizador ──────────────────────────────────────────────────────── */

    fun onEqClick() {
        isEqualizerVisible.value = true
    }

    fun onEqDismiss() {
        isEqualizerVisible.value = false
    }

    /**
     * Every edit below writes straight through to settings rather than into screen state.
     *
     * The equaliser is a preference, not a draft: there is no OK button in the design, and
     * holding a working copy here would mean deciding what to do with it when the panel is
     * dismissed by the back gesture — which is the same as saving it, only later and with a
     * chance of losing it.
     */
    private fun updateEqualizer(transform: (EqualizerSettings) -> EqualizerSettings) {
        updateSettings { it.copy(equalizer = transform(it.equalizer)) }
    }

    fun onEqEnabledToggled() = updateEqualizer { it.copy(enabled = !it.enabled) }
    fun onEqPresetSelected(preset: EqPreset) = updateEqualizer { it.withPreset(preset) }
    fun onEqBandChanged(band: EqBand, db: Int) = updateEqualizer { it.withGain(band, db) }
    fun onEqPreampChanged(db: Int) = updateEqualizer { it.withPreamp(db) }
    fun onEqBassBoostToggled() = updateEqualizer { it.copy(bassBoost = !it.bassBoost) }
    fun onEqSpatialAudioToggled() = updateEqualizer { it.copy(spatialAudio = !it.spatialAudio) }
    fun onEqReset() = updateEqualizer { it.reset() }

    /* ── Edit info ────────────────────────────────────────────────────────── */

    /**
     * Opens the tag editor, closing the overflow sheet behind it.
     *
     * Two stacked sheets would leave the editor sitting on a scrim over another sheet, and
     * dismissing the editor would drop the user back into the menu they had already left.
     */
    fun onEditInfoClick() {
        if (uiState.value.playback.currentSong == null) return
        isMoreSheetVisible.value = false
        editState.value = EditInfoState(visible = true)
    }

    fun onEditInfoDismiss() {
        editState.value = EditInfoState()
    }

    /**
     * Opens the photo picker and keeps what comes back until Save.
     *
     * A cancelled pick leaves any previous choice alone: it is an abandoned trip to the
     * gallery, not an instruction to drop a picture already chosen.
     */
    fun onPickCoverClick() {
        if (editState.value.saving) return
        viewModelScope.launch {
            val picked = runCatching { updateSongMetadata.pickCover() }.getOrNull()
            if (picked != null) editState.update { it.copy(cover = picked, error = null) }
        }
    }

    /**
     * Writes the edited tags, closing the editor only on success.
     *
     * A failure keeps the sheet open with the typed values intact — on Android this is what a
     * declined consent dialog looks like, and throwing away three fields the user just typed
     * because the system asked a question they mis-tapped would be its own bug.
     */
    fun onSaveMetadata(title: String, artist: String, album: String) {
        val song = uiState.value.playback.currentSong ?: return
        if (editState.value.saving) return

        viewModelScope.launch {
            editState.update { it.copy(saving = true, error = null) }

            val cover = editState.value.cover
            val result = runCatching { updateSongMetadata(song, title, artist, album, cover) }
                .getOrElse { MetadataWriteResult.Failed(it.message ?: "Unexpected error.") }

            editState.value = when (result) {
                is MetadataWriteResult.Success -> EditInfoState()
                // A decline is the user's own answer, not a failure — reopening the form with
                // a red error under it would be telling them off for their own choice.
                MetadataWriteResult.Declined -> EditInfoState()
                // The failure cases keep the picked cover as well as the sheet: it is part of
                // the edit the user is being handed back.
                MetadataWriteResult.Unsupported -> EditInfoState(
                    visible = true,
                    cover = cover,
                    error = "Editing tags isn't supported on this platform yet.",
                )
                // Carries the platform's own reason. "Could not save" alone left nothing to
                // act on — the cause is almost always a specific field the OS refused.
                is MetadataWriteResult.Failed -> EditInfoState(
                    visible = true,
                    cover = cover,
                    error = result.reason,
                )
            }
        }
    }

    /**
     * Steps the sleep timer to the next preset and wraps.
     *
     * The design gives this row a single tap target and a value on the right rather than a
     * picker, so cycling is the only interaction it can express. The full list stays available
     * in Settings.
     */
    fun onSleepTimerCycled() {
        updateSettings { current ->
            val options = SleepTimer.entries
            current.copy(sleepTimer = options[(options.indexOf(current.sleepTimer) + 1) % options.size])
        }
    }
}
