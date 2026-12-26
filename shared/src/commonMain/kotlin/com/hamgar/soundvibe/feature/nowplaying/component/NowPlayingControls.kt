package com.hamgar.soundvibe.feature.nowplaying.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hamgar.soundvibe.core.common.formatDuration
import com.hamgar.soundvibe.core.designsystem.component.EqualizerGlyph
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Icon
import com.hamgar.soundvibe.core.designsystem.component.MoreGlyph
import com.hamgar.soundvibe.core.designsystem.component.PlayPauseGlyph
import com.hamgar.soundvibe.core.designsystem.component.QueueGlyph
import com.hamgar.soundvibe.core.designsystem.component.RepeatGlyph
import com.hamgar.soundvibe.core.designsystem.component.SkipGlyph
import com.hamgar.soundvibe.core.designsystem.component.SpatialAudioGlyph
import com.hamgar.soundvibe.core.designsystem.component.SpeedGlyph
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.domain.model.PlaybackSpeed
import com.hamgar.soundvibe.domain.model.PlaybackState
import com.hamgar.soundvibe.domain.model.Queue
import com.hamgar.soundvibe.domain.model.RepeatMode

/*
 * The design's values, expressed against the theme.
 *
 * The deck itself stays on its own fixed palette in `turntable.kt` and does not follow the
 * light scheme: it is a drawing of a physical object, and a white turntable would be a
 * different piece of hardware rather than the same one in a lighter room.
 */
private val TitleWhite: Color @Composable @ReadOnlyComposable get() = SoundvibeColors.TextPrimary
private val ArtistGrey: Color @Composable @ReadOnlyComposable get() = SoundvibeColors.TextSecondary
private val AlbumGrey: Color @Composable @ReadOnlyComposable get() = SoundvibeColors.TextMuted
private val ChipBorder: Color @Composable @ReadOnlyComposable get() = SoundvibeColors.Overlay.copy(alpha = 0.20f)
private val ChipText: Color @Composable @ReadOnlyComposable get() = SoundvibeColors.TextSecondary
private val UtilityGrey: Color @Composable @ReadOnlyComposable get() = SoundvibeColors.TextSecondary
private val TransportWhite: Color @Composable @ReadOnlyComposable get() = SoundvibeColors.TextPrimary
private val TrackEmpty: Color @Composable @ReadOnlyComposable get() = SoundvibeColors.Overlay.copy(alpha = 0.13f)
private val TimeGrey: Color @Composable @ReadOnlyComposable get() = SoundvibeColors.TextSecondary
private val PlayRing: Color @Composable @ReadOnlyComposable get() = SoundvibeColors.Overlay.copy(alpha = 0.50f)
private val PlayWell: Color @Composable @ReadOnlyComposable get() = SoundvibeColors.Overlay.copy(alpha = 0.05f)

/**
 * Everything below the swapping pane on the turntable screen: the track metadata, the utility
 * row, the seek bar and the transport.
 *
 * A sibling of the tab content rather than part of it, which is how the design has it — the
 * pane above changes between the deck, the lyrics and the library, while the track you are
 * listening to and the controls for it stay exactly where they are. Owning them from
 * [com.hamgar.soundvibe.feature.nowplaying.NowPlayingScreen] is what stops the transport
 * vanishing the moment you look at the lyrics.
 *
 * Every control in the utility row lights the **accent** when it is doing something, and stays
 * grey when it is not. That is the row's whole job: it is the only place that answers "is
 * anything changing what I am hearing?" without opening four different panels. A control that
 * looked identical whether or not it was in force would make the row decorative — which is
 * what the hard-coded "1.0x" made of the speed control for as long as it sat there.
 */
@Composable
fun NowPlayingControls(
    playback: PlaybackState,
    isHiRes: Boolean,
    queue: Queue,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onRepeatModeCycled: () -> Unit,
    onQueueClick: () -> Unit,
    modifier: Modifier = Modifier,
    showUtilityRow: Boolean = true,
    isLiked: Boolean = false,
    onLikeToggled: () -> Unit = {},
    onLiveClick: () -> Unit = {},
    isBroadcasting: Boolean = false,
    isSharing: Boolean = false,
    canBroadcast: Boolean = false,
    broadcastMessage: String? = null,
    onEqClick: () -> Unit = {},
    isEqualizerOn: Boolean = false,
    onSpeedClick: () -> Unit = {},
    /** Lit whenever a sleep timer is counting down. The timer itself lives behind the overflow
     *  sheet, so this is the only sign of it on the player. */
    isSleepTimerOn: Boolean = false,
    onMoreClick: () -> Unit = {},
) {
    val song = playback.currentSong

    Column(modifier = modifier.fillMaxWidth()) {
        TrackMetadata(
            title = song?.title ?: "Nothing playing",
            artist = song?.artist.orEmpty(),
            album = song?.album,
            isHiRes = isHiRes,
            isLiked = isLiked,
            onLikeToggled = onLikeToggled,
        )

        if (showUtilityRow) {
            UtilityRow(
                onLiveClick = onLiveClick,
                isBroadcasting = isBroadcasting,
                isSharing = isSharing,
                canBroadcast = canBroadcast,
                broadcastMessage = broadcastMessage,
                onEqClick = onEqClick,
                isEqualizerOn = isEqualizerOn,
                speed = playback.speed,
                onSpeedClick = onSpeedClick,
                isSleepTimerOn = isSleepTimerOn,
                onMoreClick = onMoreClick,
            )
        }

        SeekBar(
            positionMs = playback.positionMs,
            durationMs = playback.durationMs,
            onSeekTo = onSeekTo,
        )

        TransportRow(
            isPlaying = playback.isPlaying,
            repeatMode = queue.repeatMode,
            onTogglePlayPause = onTogglePlayPause,
            onSkipNext = onSkipNext,
            onSkipPrevious = onSkipPrevious,
            onRepeatModeCycled = onRepeatModeCycled,
            onQueueClick = onQueueClick,
        )
    }
}

/* ── Metadatos ────────────────────────────────────────────────────────────── */
@Composable
private fun TrackMetadata(
    title: String,
    artist: String,
    album: String?,
    isHiRes: Boolean,
    isLiked: Boolean,
    onLikeToggled: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 22.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Left-aligned, and weighted so a long title ellipsises instead of shoving the heart
        // off the edge.
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = 29.sp,
                    lineHeight = 31.sp,
                    letterSpacing = (-0.7).sp,
                ),
                color = TitleWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                modifier = Modifier.padding(top = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = artist,
                    style = MaterialTheme.typography.bodyLarge,
                    color = ArtistGrey,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (isHiRes) HiResChip()
            }
            // Only when there is a name to show: an online track whose response never
            // carried one (a search result) leaves the album blank, and a blank line
            // here would read as a missing thing rather than as nothing to say.
            if (!album.isNullOrBlank()) {
                Text(
                    text = album,
                    style = MaterialTheme.typography.bodyMedium,
                    color = AlbumGrey,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 5.dp),
                )
            }
        }

        Icon(
            imageVector = if (isLiked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
            contentDescription = if (isLiked) "Remove from Liked Songs" else "Add to Liked Songs",
            tint = if (isLiked) MaterialTheme.colorScheme.primary else ChipText,
            modifier = Modifier.padding(top = 4.dp).size(28.dp).clickable(onClick = onLikeToggled),
        )
    }
}

@Composable
private fun HiResChip() {
    Text(
        text = "HI-RES",
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 0.55.sp),
        color = ChipText,
        modifier = Modifier
            .border(1.dp, ChipBorder, RoundedCornerShape(3.dp))
            .padding(horizontal = 4.dp, vertical = 1.dp),
    )
}

/* ── Fila de utilidades ───────────────────────────────────────────────────── */
@Composable
private fun UtilityRow(
    onLiveClick: () -> Unit,
    isBroadcasting: Boolean,
    isSharing: Boolean,
    canBroadcast: Boolean,
    broadcastMessage: String?,
    onEqClick: () -> Unit,
    isEqualizerOn: Boolean,
    speed: PlaybackSpeed,
    onSpeedClick: () -> Unit,
    isSleepTimerOn: Boolean,
    onMoreClick: () -> Unit,
) {
    val caption = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 1.1.sp)

    Column(modifier = Modifier.fillMaxWidth()) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 30.dp, end = 30.dp, top = 26.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Sharing what you are playing. Hidden outright when the device cannot encode Opus:
        // a control that silently does nothing is worse than one that is not there.
        if (canBroadcast) {
            // Three states, not two, because sharing and broadcasting came apart:
            //
            //   SHARE   — off. Nobody can see what is playing.
            //   ON      — friends can see this and tune in, but nothing is being sent yet.
            //   LIVE    — somebody tuned in and audio is going out.
            //
            // Both "on" states are lit, since what the user needs at a glance is whether they
            // are visible; LIVE is the accent because that is the one costing battery and data.
            val liveColor = when {
                isBroadcasting -> SoundvibeColors.Accent
                isSharing -> SoundvibeColors.TextSecondary
                else -> UtilityGrey
            }

            Row(
                modifier = Modifier.clickable(onClick = onLiveClick),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                SpatialAudioGlyph(size = 23.dp, color = liveColor)
                Text(
                    text = when {
                        isBroadcasting -> "LIVE"
                        isSharing -> "ON"
                        else -> "OFF AIR"
                    },
                    style = caption,
                    color = liveColor,
                )
            }
        }

        EqualizerGlyph(
            width = 18.dp,
            height = 19.dp,
            color = if (isEqualizerOn) SoundvibeColors.Accent else UtilityGrey,
            modifier = Modifier.clickable(onClick = onEqClick),
        )

        // The mark and the value take the accent together: a lit glyph beside a grey "1.5x"
        // would read as two separate facts about two separate things.
        val speedColor = if (speed.isModified) SoundvibeColors.Accent else UtilityGrey
        Row(
            modifier = Modifier.clickable(onClick = onSpeedClick),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            SpeedGlyph(size = 21.dp, color = speedColor)
            Text(
                text = speed.label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 0.sp),
                color = speedColor,
            )
        }

        // Overflow lights for what is running *inside* it — the sleep timer. Without this a
        // countdown set an hour ago is invisible until the music stops on its own, which reads
        // as a bug rather than as the timer doing exactly what it was asked to.
        MoreGlyph(
            size = 20.dp,
            color = if (isSleepTimerOn) SoundvibeColors.Accent else UtilityGrey,
            modifier = Modifier.clickable(onClick = onMoreClick),
        )
    }

    // Why sharing did not start. Without this the whole failure is invisible: the button
    // simply stays grey and the user has no idea whether they missed it or it refused.
//    broadcastMessage?.let { message ->
//        Text(
//            text = message,
//            style = MaterialTheme.typography.bodySmall,
//            color = UtilityGrey,
//            textAlign = TextAlign.Center,
//            modifier = Modifier.fillMaxWidth().padding(start = 30.dp, end = 30.dp, top = 10.dp),
//        )
//    }
    }
}

/* ── Barra de progreso ────────────────────────────────────────────────────── */
/**
 * The seek bar, hand-drawn rather than a Material `Slider`: the design's thumb is 13dp
 * against a 4dp track, which is well inside what `SliderDefaults` will render, and its
 * ripple/hover halo has no place on this screen.
 */
@Composable
private fun SeekBar(positionMs: Long, durationMs: Long, onSeekTo: (Long) -> Unit) {
    val density = LocalDensity.current
    var trackWidthPx by remember { mutableIntStateOf(0) }
    val thumb = 13.dp

    val fraction = if (durationMs > 0L) {
        (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    // The thumb's centre travels the full width, but its body must stay inside the bar, so
    // the fill and the offset are measured against the track and the thumb is nudged back
    // by half its own width.
    val trackWidthDp = with(density) { trackWidthPx.toDp() }
    val filled = trackWidthDp * fraction

    fun seekToX(x: Float) {
        if (trackWidthPx <= 0 || durationMs <= 0L) return
        val target = (x / trackWidthPx).coerceIn(0f, 1f) * durationMs
        onSeekTo(target.toLong())
    }

    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(top = 24.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(16.dp)
                .onSizeChanged { trackWidthPx = it.width }
                .pointerInput(durationMs) {
                    detectTapGestures { offset -> seekToX(offset.x) }
                }
                .pointerInput(durationMs) {
                    detectHorizontalDragGestures { change, _ -> seekToX(change.position.x) }
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(TrackEmpty),
            )
            Box(
                modifier = Modifier
                    .width(filled)
                    .height(4.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(TransportWhite),
            )
            Box(
                modifier = Modifier
                    .offset(x = filled - thumb / 2f)
                    .size(thumb)
                    .clip(CircleShape)
                    .background(TransportWhite),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            val timeStyle = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp, letterSpacing = 0.sp)
            Text(formatDuration(positionMs), style = timeStyle, color = TimeGrey)
            Text(formatDuration(durationMs), style = timeStyle, color = TimeGrey)
        }
    }
}

/* ── Transporte ───────────────────────────────────────────────────────────── */
@Composable
private fun TransportRow(
    isPlaying: Boolean,
    repeatMode: RepeatMode,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onRepeatModeCycled: () -> Unit,
    onQueueClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 26.dp, end = 26.dp, top = 20.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RepeatControl(mode = repeatMode, onClick = onRepeatModeCycled)

        SkipGlyph(
            forward = false,
            size = 21.dp,
            color = TransportWhite,
            modifier = Modifier.clickable(onClick = onSkipPrevious),
        )

        Box(
            modifier = Modifier
                .size(68.dp)
                .clip(CircleShape)
                .background(PlayWell)
                .border(1.8.dp, PlayRing, CircleShape)
                .clickable(onClick = onTogglePlayPause),
            contentAlignment = Alignment.Center,
        ) {
            PlayPauseGlyph(isPlaying = isPlaying, size = 26.dp, color = TransportWhite)
        }

        SkipGlyph(
            forward = true,
            size = 21.dp,
            color = TransportWhite,
            modifier = Modifier.clickable(onClick = onSkipNext),
        )

        QueueGlyph(
            size = 22.dp,
            color = TransportWhite,
            modifier = Modifier.clickable(onClick = onQueueClick),
        )
    }
}

/**
 * Repeat, dimmed when off. The design distinguishes only two states by opacity, which leaves
 * ALL and ONE looking identical — the trailing "1" is what separates them.
 */
@Composable
private fun RepeatControl(mode: RepeatMode, onClick: () -> Unit) {
    Row(
        modifier = Modifier.clickable(onClick = onClick).alpha(if (mode == RepeatMode.OFF) 0.45f else 1f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RepeatGlyph(size = 26.dp, color = TransportWhite)
        if (mode == RepeatMode.ONE) {
            Spacer(Modifier.width(2.dp))
            Text(
                text = "1",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 0.sp),
                color = TransportWhite,
            )
        }
    }
}
