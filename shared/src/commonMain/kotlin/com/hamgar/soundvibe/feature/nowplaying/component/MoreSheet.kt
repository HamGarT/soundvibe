package com.hamgar.soundvibe.feature.nowplaying.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import com.hamgar.soundvibe.core.common.formatStorageSize
import com.hamgar.soundvibe.core.designsystem.component.ScrimBackdrop
import com.hamgar.soundvibe.core.designsystem.component.ArtworkImage
import com.hamgar.soundvibe.core.designsystem.component.ChevronRight
import com.hamgar.soundvibe.core.designsystem.component.ClockGlyph
import com.hamgar.soundvibe.core.designsystem.component.EditGlyph
import com.hamgar.soundvibe.core.designsystem.component.EqualizerGlyph
import com.hamgar.soundvibe.core.designsystem.component.InfoGlyph
import com.hamgar.soundvibe.core.designsystem.component.PersonAddGlyph
import com.hamgar.soundvibe.core.designsystem.component.QueueGlyph
import com.hamgar.soundvibe.core.designsystem.component.SpeedGlyph
import com.hamgar.soundvibe.core.designsystem.component.SpatialAudioGlyph
import com.hamgar.soundvibe.core.designsystem.component.TrashGlyph
import com.hamgar.soundvibe.core.designsystem.component.placeholderAvatarColor
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.domain.model.SleepTimer
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.model.artwork
import com.hamgar.soundvibe.feature.queue.SheetTransitionMillis

private val SheetCorner = 22.dp

/**
 * How much of a row the trailing value may take before it ellipsises.
 *
 * Only the "File info" URI ever reaches it; every other value is a word or two. Generous
 * enough to show the tail of a path, tight enough that it can never crowd out the label.
 */
private val ValueMaxWidth = 150.dp

/** The design's `#d9556a`. Fixed rather than themed — a destructive action reads as red in
 *  both schemes, and the light palette has no red to borrow. Shared with [EditInfoSheet], which
 *  uses it for validation errors. */
internal val DangerRed = Color(0xFFD9556A)

/**
 * The overflow sheet behind the player's `⋯`.
 *
 * Rows fall into two groups. [onCycleSleepTimer] and the file details are real: the timer is a
 * stored preference and the metadata comes off the track. The rest — audience, invites,
 * listeners, playlists, delete — are affordances the design specifies for features that have
 * no use cases in `domain/` yet, so they take callbacks that default to doing nothing rather
 * than pretending. They are parameters so wiring them later needs no change here.
 */
@Composable
fun MoreSheet(
    visible: Boolean,
    song: Song?,
    sleepTimer: SleepTimer,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    listenerIds: List<String> = emptyList(),
    audienceLabel: String = "Only me",
    playlistLabel: String = "None",
    onCycleSleepTimer: () -> Unit = {},
    onOpenAudience: () -> Unit = {},
    onInviteFriends: () -> Unit = {},
    onAddToPlaylist: () -> Unit = {},
    onDeleteTrack: () -> Unit = {},
    onShowFileInfo: () -> Unit = {},
    onEditInfo: () -> Unit = {},
    showPlayerTools: Boolean = false,
    canBroadcast: Boolean = false,
    isSharing: Boolean = false,
    isEqualizerOn: Boolean = false,
    speedLabel: String = "1x",
    onLiveClick: () -> Unit = {},
    onEqClick: () -> Unit = {},
    onSpeedClick: () -> Unit = {},
    onQueueClick: () -> Unit = {},
) {
    Box(modifier = modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(SheetTransitionMillis)),
            exit = fadeOut(tween(SheetTransitionMillis)),
            modifier = Modifier.matchParentSize(),
        ) {
            ScrimBackdrop(onDismiss = onDismiss, alpha = 0.55f)
        }

        // Slides its own full height, so it starts entirely off-screen and arrives at rest.
        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically(tween(SheetTransitionMillis, easing = FastOutSlowInEasing)) { it },
            exit = slideOutVertically(tween(SheetTransitionMillis, easing = FastOutSlowInEasing)) { it },
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
        val scrollState = rememberScrollState()
        val dismissDistance = with(LocalDensity.current) { 72.dp.toPx() }
        val currentOnDismiss by rememberUpdatedState(onDismiss)
        val swipeToDismiss = remember(scrollState, dismissDistance) {
            object : NestedScrollConnection {
                var dragged = 0f

                override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                    if (source != NestedScrollSource.UserInput || scrollState.value != 0) {
                        dragged = 0f
                        return Offset.Zero
                    }
                    if (available.y <= 0f) {
                        dragged = 0f
                        return Offset.Zero
                    }
                    dragged += available.y
                    if (dragged >= dismissDistance) {
                        dragged = 0f
                        currentOnDismiss()
                    }
                    return Offset(0f, available.y)
                }

                override suspend fun onPreFling(available: Velocity): Velocity {
                    dragged = 0f
                    return Velocity.Zero
                }
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .nestedScroll(swipeToDismiss)
                .dropShadow(
                    shape = RoundedCornerShape(topStart = SheetCorner, topEnd = SheetCorner),
                    shadow = Shadow(
                        radius = 40.dp,
                        color = Color.Black,
                        offset = DpOffset(0.dp, (-18).dp),
                        alpha = 0.9f,
                    ),
                )
                .clip(RoundedCornerShape(topStart = SheetCorner, topEnd = SheetCorner))
                .background(SoundvibeColors.Surface)
                // After the fill, so the surface reaches the physical edge and only the
                // content is held clear of the navigation bar.
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                .verticalScroll(scrollState)
                .padding(start = 22.dp, end = 22.dp, top = 14.dp, bottom = 26.dp),
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(bottom = 16.dp)
                    .size(width = 44.dp, height = 4.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(SoundvibeColors.Overlay.copy(alpha = 0.18f)),
            )

            TrackHeader(song = song)

            // First of the rows, and above the sleep timer: it is the only one here that
            // changes the track itself rather than the session around it, and it is what
            // someone opening this sheet from a mislabelled track is looking for.
            SheetRow(
                icon = { EditGlyph(size = 21.dp) },
                label = "Edit info",
                value = song?.artist,
                onClick = onEditInfo,
            )

            SheetRow(
                icon = { ClockGlyph(size = 21.dp, color = SoundvibeColors.TextSecondary) },
                label = "Sleep timer",
                value = sleepTimer.label,
                valueColor = if (sleepTimer == SleepTimer.OFF) {
                    SoundvibeColors.TextSecondary
                } else {
                    SoundvibeColors.Accent
                },
                onClick = onCycleSleepTimer,
            )

            if (showPlayerTools) {
                if (canBroadcast) {
                    SheetRow(
                        icon = { SpatialAudioGlyph(size = 21.dp, color = SoundvibeColors.TextSecondary) },
                        label = "On air",
                        value = if (isSharing) "On" else "Off",
                        onClick = onLiveClick,
                    )
                }
                SheetRow(
                    icon = { EqualizerGlyph(width = 21.dp, height = 21.dp, color = SoundvibeColors.TextSecondary) },
                    label = "Equalizer",
                    value = if (isEqualizerOn) "On" else "Off",
                    onClick = onEqClick,
                )
                SheetRow(
                    icon = { SpeedGlyph(size = 21.dp, color = SoundvibeColors.TextSecondary) },
                    label = "Playback speed",
                    value = speedLabel,
                    onClick = onSpeedClick,
                )
                SheetRow(
                    icon = { QueueGlyph(size = 21.dp, color = SoundvibeColors.TextSecondary) },
                    label = "Queue",
                    onClick = onQueueClick,
                )
            }

            SheetRow(
                icon = { SpatialAudioGlyph(size = 21.dp, color = SoundvibeColors.TextSecondary) },
                label = "Who can listen",
                value = audienceLabel,
                valueColor = SoundvibeColors.Accent,
                onClick = onOpenAudience,
            )

            SheetRow(
                icon = { PersonAddGlyph(size = 21.dp) },
                label = "Invite friends to listen",
                onClick = onInviteFriends,
            )

            SheetRow(
                icon = { Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = null, tint = SoundvibeColors.TextSecondary, modifier = Modifier.size(21.dp)) },
                label = "Add to playlist",
                value = playlistLabel,
                trailing = { ChevronRight(size = 18.dp, color = SoundvibeColors.TextSecondary) },
                onClick = onAddToPlaylist,
            )

            SheetRow(
                icon = { ListenerDots(listenerIds) },
                label = "Listeners",
                value = listenerIds.size.toString(),
                onClick = onOpenAudience,
            )

            // Two taps rather than a confirmation dialog. The row is already a destructive
            // colour, so arming it in place says the same thing a dialog would without
            // covering the track it is about to delete.
            var confirmingDelete by remember { mutableStateOf(false) }

            // Reset whenever the sheet closes, so it never reopens already armed — that would
            // turn the first tap of a fresh session into a delete.
            LaunchedEffect(visible) { if (!visible) confirmingDelete = false }

            SheetRow(
                icon = { TrashGlyph(size = 21.dp, color = DangerRed) },
                label = if (confirmingDelete) "Tap again to delete" else "Delete from device",
                labelColor = DangerRed,
                value = song?.let { "Permanent" }.takeIf { confirmingDelete },
                valueColor = DangerRed,
                onClick = {
                    if (confirmingDelete) {
                        onDeleteTrack()
                        confirmingDelete = false
                    } else {
                        confirmingDelete = true
                    }
                },
            )

            SheetRow(
                icon = { InfoGlyph(size = 21.dp) },
                label = "File info",
                value = song?.uri.orEmpty(),
                showDivider = false,
                onClick = onShowFileInfo,
            )
        }
        }
    }
}

@Composable
private fun TrackHeader(song: Song?) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ArtworkImage(model = song?.artwork, size = 44.dp, cornerRadius = 9.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song?.title ?: "Nothing playing",
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                    color = SoundvibeColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    // The design's `fileMeta` — the track as a *file*, which is the frame the
                    // rest of this sheet is in.
                    text = song?.let { "${it.format.label} · ${formatStorageSize(it.sizeBytes)}" }.orEmpty(),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 0.sp),
                    color = SoundvibeColors.TextSecondary,
                    maxLines = 1,
                    modifier = Modifier.padding(top = 3.dp),
                )
            }
        }
        Divider()
    }
}

/**
 * Overlapping avatars, ringed in the sheet's own surface so the stack reads as depth rather
 * than as one blob. Kept to three — past that the row is a count, not a picture.
 */
@Composable
private fun ListenerDots(listenerIds: List<String>) {
    Box(modifier = Modifier.size(width = 21.dp, height = 15.dp)) {
        listenerIds.take(3).forEachIndexed { index, id ->
            Box(
                modifier = Modifier
                    .offset(x = (index * 6).dp)
                    .size(15.dp)
                    .clip(CircleShape)
                    .background(placeholderAvatarColor(id))
                    .border(1.5.dp, SoundvibeColors.Surface, CircleShape),
            )
        }
    }
}

@Composable
private fun SheetRow(
    icon: @Composable () -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    value: String? = null,
    valueColor: Color? = null,
    labelColor: Color? = null,
    showDivider: Boolean = true,
    trailing: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    Column(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(vertical = 15.dp),
            horizontalArrangement = Arrangement.spacedBy(15.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            icon()
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                color = labelColor ?: SoundvibeColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (!value.isNullOrEmpty()) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, letterSpacing = 0.sp),
                    color = valueColor ?: SoundvibeColors.TextSecondary,
                    maxLines = 1,
                    textAlign = TextAlign.End,
                    // Ellipsised from the *start*: a file path's tail is the part that
                    // identifies it, and the head is the same for every track on the device.
                    overflow = TextOverflow.StartEllipsis,
                    // Capped width rather than a second weight. Two weighted children split
                    // the free space evenly, which parked the value against the middle of the
                    // row with all the slack stranded to its right — "Sleep timer" and "Off"
                    // ended up almost touching. Unweighted, it is measured first at its own
                    // width and the label's weight then absorbs everything left over, which is
                    // what pushes the value out to the right edge where it belongs.
                    modifier = Modifier.widthIn(max = ValueMaxWidth),
                )
            }
            trailing?.invoke()
        }
        if (showDivider) Divider()
    }
}

@Composable
private fun Divider() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(SoundvibeColors.Overlay.copy(alpha = 0.07f)),
    )
}
