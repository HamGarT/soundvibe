package com.hamgar.soundvibe.feature.nowplaying

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hamgar.soundvibe.core.designsystem.component.ChevronDown
import com.hamgar.soundvibe.core.designsystem.component.ShareGlyph
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.core.navigation.NowPlayingTab
import com.hamgar.soundvibe.domain.model.SleepTimer
import com.hamgar.soundvibe.feature.nowplaying.component.EditInfoSheet
import com.hamgar.soundvibe.feature.nowplaying.component.AudienceSheet
import com.hamgar.soundvibe.feature.nowplaying.component.MoreSheet
import com.hamgar.soundvibe.feature.nowplaying.component.PlaylistPickerSheet
import com.hamgar.soundvibe.feature.nowplaying.component.NowPlayingControls
import com.hamgar.soundvibe.feature.nowplaying.equalizer.EqualizerScreen
import com.hamgar.soundvibe.feature.nowplaying.library.NowPlayingLibraryTab
import com.hamgar.soundvibe.feature.queue.QueueSheet
import com.hamgar.soundvibe.feature.queue.SheetTransitionMillis
import org.koin.compose.viewmodel.koinViewModel

private val TabSeparator: Color
    @Composable @ReadOnlyComposable get() = SoundvibeColors.Overlay.copy(alpha = 0.18f)

/** The player screen. Hosts the Library · Song · Lyrics tabs described in the design
 *  spec and, on top of everything, the queue sheet — a modal overlay rather than a
 *  route (see [com.hamgar.soundvibe.core.navigation.Route]).
 *
 *  This screen draws its own header, so it is listed in `routesWithOwnHeader` in `App.kt`
 *  and gets no `TopAppBar` stacked above it. */
@Composable
fun NowPlayingScreen(
    modifier: Modifier = Modifier,
    onCollapse: () -> Unit = {},
    onShare: () -> Unit = {},
    onOpenLyricsEditor: () -> Unit = {},
    /**
     * Applied to the screen's own content, not to this composable.
     *
     * The sheets below are siblings of that content and must reach the physical bottom edge —
     * inset them and they stop short of the navigation bar, leaving a strip of page underneath
     * so they read as floating panels rather than as something pulled up from the edge.
     */
    contentPadding: PaddingValues = PaddingValues(),
    viewModel: NowPlayingViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val relatedTracks by viewModel.relatedTracks.collectAsStateWithLifecycle()
    val baseTab = if (uiState.selectedTab == NowPlayingTab.LYRICS) NowPlayingTab.SONG else uiState.selectedTab

    Box(modifier = modifier.fillMaxSize()) {
        if (baseTab == NowPlayingTab.SONG) {
            CoverPlayer(
                state = uiState,
                viewModel = viewModel,
                onCollapse = onCollapse,
                contentPadding = contentPadding,
            )
        } else Column(modifier = Modifier.fillMaxSize().padding(contentPadding)) {
            NowPlayingHeader(
                selectedTab = baseTab,
                onTabSelected = viewModel::onTabSelected,
                onCollapse = onCollapse,
                onShare = onShare,
            )

            // Only this pane swaps. Weighted so it absorbs whatever height is left over,
            // which keeps the controls below pinned to the same place on every tab — the
            // point of hoisting them out of SongTab in the first place.
            Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                NowPlayingLibraryTab(modifier = Modifier.fillMaxSize())
            }

            NowPlayingControls(
                playback = uiState.playback,
                isLiked = uiState.isCurrentSongLiked,
                onLikeToggled = viewModel::onLikeToggled,
                isHiRes = uiState.isHiRes,
                queue = uiState.queue,
                onTogglePlayPause = viewModel::onTogglePlayPause,
                onSeekTo = viewModel::onSeekTo,
                onSkipNext = viewModel::onSkipNext,
                onSkipPrevious = viewModel::onSkipPrevious,
                onRepeatModeCycled = viewModel::onRepeatModeCycled,
                onQueueClick = viewModel::onQueueClick,
                onEqClick = viewModel::onEqClick,
                isEqualizerOn = uiState.equalizer.enabled,
                onSpeedClick = viewModel::onSpeedClick,
                isSleepTimerOn = uiState.sleepTimer != SleepTimer.OFF,
                onMoreClick = viewModel::onMoreClick,
                showUtilityRow = uiState.showUtilityRow,
                onLiveClick = viewModel::onLiveClick,
                isBroadcasting = uiState.isBroadcasting,
                isSharing = uiState.isSharing,
                canBroadcast = uiState.canBroadcast,
                broadcastMessage = uiState.broadcastMessage,
            )
        }

        AnimatedVisibility(
            visible = uiState.selectedTab == NowPlayingTab.LYRICS,
            enter = slideInVertically(tween(SheetTransitionMillis, easing = FastOutSlowInEasing)) { it },
            exit = slideOutVertically(tween(SheetTransitionMillis, easing = FastOutSlowInEasing)) { it },
            modifier = Modifier.matchParentSize(),
        ) {
            LyricsPlayer(
                state = uiState,
                viewModel = viewModel,
                onEditLyrics = onOpenLyricsEditor,
                onShare = onShare,
                contentPadding = contentPadding,
            )
        }

        // Called unconditionally, with visibility passed in: wrapped in an `if`, dismissing
        // one would drop it from the composition instantly and there would be nothing left to
        // animate out.
        QueueSheet(
            visible = uiState.isQueueSheetVisible,
            queue = uiState.queue,
            relatedTracks = relatedTracks,
            onItemClick = viewModel::onQueueItemSelected,
            onRelatedClick = viewModel::onRelatedTrackAdded,
            onDismiss = viewModel::onQueueDismiss,
        )

        MoreSheet(
            visible = uiState.isMoreSheetVisible,
            song = uiState.playback.currentSong,
            sleepTimer = uiState.sleepTimer,
            onCycleSleepTimer = viewModel::onSleepTimerCycled,
            onDeleteTrack = viewModel::onDeleteTrack,
            onDismiss = viewModel::onMoreDismiss,
            onEditInfo = viewModel::onEditInfoClick,
            playlistLabel = uiState.playlistLabel,
            onAddToPlaylist = viewModel::onAddToPlaylistClick,
            listenerIds = uiState.listeners,
            audienceLabel = uiState.audienceLabel,
            onOpenAudience = viewModel::onAudienceClick,
            showPlayerTools = true,
            canBroadcast = uiState.canBroadcast,
            isSharing = uiState.isSharing,
            isEqualizerOn = uiState.equalizer.enabled,
            speedLabel = uiState.playback.speed.label,
            onLiveClick = viewModel::onLiveClick,
            onEqClick = {
                viewModel.onMoreDismiss()
                viewModel.onEqClick()
            },
            onSpeedClick = viewModel::onSpeedClick,
            onQueueClick = {
                viewModel.onMoreDismiss()
                viewModel.onQueueClick()
            },
        )

        // After MoreSheet in the Box so it draws over it: opening this one closes that one,
        // but the overflow sheet is still sliding out as this arrives.
        AudienceSheet(
            visible = uiState.isAudienceSheetVisible,
            audience = uiState.audience,
            friends = uiState.audienceFriends,
            canListen = { uiState.audienceAllowed.contains(it.id) },
            onDismiss = viewModel::onAudienceDismiss,
            onAudienceChange = viewModel::onAudienceChange,
            onFriendToggle = viewModel::onAudienceFriendToggle,
        )

        // After MoreSheet in the Box, so it draws over it — the two are never both open, but
        // the overflow sheet is still animating out as this one animates in.
        EditInfoSheet(
            visible = uiState.isEditInfoSheetVisible,
            song = uiState.playback.currentSong,
            isSaving = uiState.isSavingMetadata,
            errorMessage = uiState.metadataError,
            onDismiss = viewModel::onEditInfoDismiss,
            onSave = viewModel::onSaveMetadata,
            hasPickedCover = uiState.hasPickedCover,
            onPickCover = viewModel::onPickCoverClick,
        )

        PlaylistPickerSheet(
            visible = uiState.isPlaylistPickerVisible,
            playlists = uiState.playlists.filterNot { it.isLikedSongs },
            checkedPlaylistIds = uiState.playlistIdsContainingSong,
            onDismiss = viewModel::onPlaylistPickerDismiss,
            onTogglePlaylist = viewModel::onPlaylistToggled,
            onCreatePlaylist = viewModel::onCreatePlaylistWithSong,
        )

        // Last in the Box, so it draws over every sheet: this one is a screen pushed on top of
        // the player rather than a panel floating above it, and anything still animating out
        // belongs behind it. Its content is inset like the screen's own, while its fill stays
        // full-bleed — see the note on `contentPadding`.
        EqualizerScreen(
            visible = uiState.isEqualizerVisible,
            settings = uiState.equalizer,
            onClose = viewModel::onEqDismiss,
            onToggleEnabled = viewModel::onEqEnabledToggled,
            onPresetSelected = viewModel::onEqPresetSelected,
            onBandGainChange = viewModel::onEqBandChanged,
            onPreampChange = viewModel::onEqPreampChanged,
            onToggleBassBoost = viewModel::onEqBassBoostToggled,
            onToggleSpatialAudio = viewModel::onEqSpatialAudioToggled,
            onReset = viewModel::onEqReset,
            contentPadding = contentPadding,
        )
    }
}

/**
 * Collapse chevron, the three tab labels, and a share action.
 *
 * Deliberately not a Material `TabRow`: the design's tabs are an inline, centred group
 * separated by hairlines and marked only by text colour. A `TabRow` spreads its tabs across
 * the full width and draws a sliding underline indicator, neither of which can be turned off
 * without replacing the indicator and measuring policy anyway.
 */
@Composable
private fun NowPlayingHeader(
    selectedTab: NowPlayingTab,
    onTabSelected: (NowPlayingTab) -> Unit,
    onCollapse: () -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 22.dp, end = 22.dp, top = 14.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        ChevronDown(modifier = Modifier.clickable(onClick = onCollapse))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(11.dp),
        ) {
            NowPlayingTab.entries.forEachIndexed { index, tab ->
                if (index > 0) {
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(11.dp)
                            .background(TabSeparator),
                    )
                }
                Text(
                    text = tab.name.lowercase().replaceFirstChar(Char::uppercase),

                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 13.sp,
                    ),
                    color = if (tab == selectedTab) {
                        SoundvibeColors.TextPrimary
                    } else {
                        SoundvibeColors.TextSecondary
                    },
                    modifier = Modifier.clickable { onTabSelected(tab) },
                )
            }
        }

        ShareGlyph(modifier = Modifier.clickable(onClick = onShare))
    }
}
