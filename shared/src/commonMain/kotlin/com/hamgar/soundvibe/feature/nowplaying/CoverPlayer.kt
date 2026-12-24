package com.hamgar.soundvibe.feature.nowplaying

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Help
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.PlaylistAdd
import androidx.compose.material.icons.outlined.QueueMusic
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hamgar.soundvibe.core.common.formatDuration
import com.hamgar.soundvibe.core.designsystem.component.ArtworkFill
import com.hamgar.soundvibe.core.designsystem.component.ChevronDown
import com.hamgar.soundvibe.core.designsystem.component.HeartGlyph
import com.hamgar.soundvibe.core.designsystem.component.MoreGlyph
import com.hamgar.soundvibe.core.designsystem.component.PlayPauseGlyph
import com.hamgar.soundvibe.core.designsystem.component.RepeatGlyph
import com.hamgar.soundvibe.core.designsystem.component.ShuffleGlyph
import com.hamgar.soundvibe.core.designsystem.component.SkipGlyph
import com.hamgar.soundvibe.core.navigation.NowPlayingTab
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.domain.model.artwork
import com.hamgar.soundvibe.domain.model.RepeatMode
import com.hamgar.soundvibe.feature.nowplaying.song.TurntableDeck

@Composable
internal fun CoverPlayer(
    state: NowPlayingUiState,
    viewModel: NowPlayingViewModel,
    onCollapse: () -> Unit,
    contentPadding: PaddingValues,
) {
    val playback = state.playback
    val artwork = playback.currentSong?.artwork
    val ink = SoundvibeColors.TextPrimary
    val accent = SoundvibeColors.Accent
    val surface = SoundvibeColors.Surface
    val page = SoundvibeColors.Page
    val density = LocalDensity.current
    var trackWidthPx by remember { mutableIntStateOf(0) }
    val shade = if (SoundvibeColors.IsDark) 0.6f else 0.18f
    Box(modifier = Modifier.fillMaxSize().background(page)) {
        if (artwork != null) {
            ArtworkFill(
                model = artwork,
                placeholder = {},
                modifier = Modifier.fillMaxSize().blur(90.dp),
            )
        }
        Box(
            modifier = Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    colors = listOf(
                        page.copy(alpha = shade),
                        page.copy(alpha = 0.7f),
                        page.copy(alpha = 0.96f),
                    ),
                ),
            ),
        )
        Column(modifier = Modifier.fillMaxSize().padding(contentPadding)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier.size(48.dp).clip(CircleShape).background(surface.copy(alpha = 0.82f))
                        .clickable(onClick = onCollapse),
                    contentAlignment = Alignment.Center,
                ) {
                    ChevronDown()
                }
                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Playing from", style = MaterialTheme.typography.bodySmall, color = SoundvibeColors.TextSecondary)
                    Text(state.playlistLabel.takeUnless { it == "None" } ?: "Your library",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Box(
                    modifier = Modifier.size(48.dp).clip(CircleShape).background(surface.copy(alpha = 0.82f))
                        .clickable(onClick = viewModel::onMoreClick),
                    contentAlignment = Alignment.Center,
                ) {
                    MoreGlyph(color = ink)
                }
            }
            BoxWithConstraints(
                modifier = Modifier.fillMaxWidth().weight(1f).padding(horizontal = 24.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                val coverSize = minOf(maxWidth, maxHeight)
                if (state.turntablePlayer) {
                    TurntableDeck(
                        isPlaying = playback.isPlaying,
                        size = coverSize,
                        artwork = artwork,
                        spinPlatter = state.spinRecord,
                    )
                } else {
                    Box(
                        modifier = Modifier.size(coverSize).clip(RoundedCornerShape(32.dp))
                            .background(surface.copy(alpha = 0.5f)),
                    ) {
                        if (artwork != null) {
                            ArtworkFill(model = artwork, placeholder = {}, modifier = Modifier.fillMaxSize())
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(playback.currentSong?.title ?: "Nothing playing",
                        style = MaterialTheme.typography.headlineMedium.copy(fontSize = 19.sp, fontWeight = FontWeight.Bold),
                        color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(playback.currentSong?.artist.orEmpty(), style = MaterialTheme.typography.titleSmall,
                        color = SoundvibeColors.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Box(
                    modifier = Modifier.size(48.dp).clip(CircleShape).background(surface.copy(alpha = 0.82f)),
                    contentAlignment = Alignment.Center,
                ) {
                    HeartGlyph(filled = false, color = ink)

                }
            }
            val progress = if (playback.durationMs > 0L) {
                (playback.positionMs.toFloat() / playback.durationMs).coerceIn(0f, 1f)
            } else 0f
            val trackWidth = with(density) { trackWidthPx.toDp() }
            val filledWidth = trackWidth * progress
            Box(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(top = 22.dp)
                    .height(24.dp)
                    .onSizeChanged { trackWidthPx = it.width }
                    .pointerInput(playback.durationMs) {
                        detectTapGestures { offset ->
                            if (trackWidthPx > 0) {
                                val fraction = (offset.x / trackWidthPx).coerceIn(0f, 1f)
                                viewModel.onSeekTo((fraction * playback.durationMs).toLong())
                            }
                        }
                    }
                    .pointerInput(playback.durationMs) {
                        detectHorizontalDragGestures { change, _ ->
                            if (trackWidthPx > 0) {
                                val fraction = (change.position.x / trackWidthPx).coerceIn(0f, 1f)
                                viewModel.onSeekTo((fraction * playback.durationMs).toLong())
                            }
                        }
                    },
                contentAlignment = Alignment.CenterStart,
            ) {
                Box(Modifier.fillMaxWidth().height(2.dp)
                    .background(SoundvibeColors.Overlay.copy(alpha = 0.25f), CircleShape))
                Box(Modifier.size(width = filledWidth, height = 2.dp).background(accent, CircleShape))
                Box(Modifier.offset(x = filledWidth - 4.dp).size(8.dp).background(accent, CircleShape))
            }
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatDuration(playback.positionMs), color = SoundvibeColors.TextSecondary)
                Text(formatDuration(playback.durationMs), color = SoundvibeColors.TextSecondary)
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 26.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ShuffleGlyph(size = 19.dp, color = if (state.queue.shuffle) accent else ink,
                    modifier = Modifier.clickable(onClick = viewModel::onShuffleToggled))
                SkipGlyph(forward = false, size = 20.dp, color = ink, rounded = true,
                    modifier = Modifier.clickable(onClick = viewModel::onSkipPrevious))
                Box(
                    modifier = Modifier.size(56.dp).clip(CircleShape).background(accent)
                        .clickable(onClick = viewModel::onTogglePlayPause),
                    contentAlignment = Alignment.Center,
                ) {
                    PlayPauseGlyph(isPlaying = playback.isPlaying, size = 22.dp, color = page, rounded = true)
                }
                SkipGlyph(forward = true, size = 20.dp, color = ink, rounded = true,
                    modifier = Modifier.clickable(onClick = viewModel::onSkipNext))
                Box(
                    modifier = Modifier.size(30.dp)
                        .semantics {
                            contentDescription = when (state.queue.repeatMode) {
                                RepeatMode.OFF -> "Repeat off"
                                RepeatMode.ALL -> "Repeat all"
                                RepeatMode.ONE -> "Repeat one"
                            }
                        }
                        .clickable(onClick = viewModel::onRepeatModeCycled),
                    contentAlignment = Alignment.Center,
                ) {
                    RepeatGlyph(
                        size = 19.dp,
                        color = if (state.queue.repeatMode == RepeatMode.OFF) SoundvibeColors.TextMuted else accent,
                    )
                    if (state.queue.repeatMode == RepeatMode.ONE) {
                        Text(
                            text = "1",
                            color = accent,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.align(Alignment.BottomEnd),
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 22.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PlayerAction("Add to Crate", Modifier.weight(1.2f), onClick = viewModel::onAddToPlaylistClick) {
                    Icon(Icons.AutoMirrored.Outlined.PlaylistAdd, null, Modifier.size(20.dp), tint = ink)
                }
                PlayerAction("Lyrics", Modifier.weight(0.9f), onClick = { viewModel.onTabSelected(NowPlayingTab.LYRICS) }) {
                    Icon(Icons.Outlined.MusicNote, null, Modifier.size(20.dp), tint = ink)
                }
                PlayerAction("Queue", Modifier.weight(0.9f), onClick = viewModel::onQueueClick) {
                    Icon(Icons.AutoMirrored.Outlined.QueueMusic, null, Modifier.size(20.dp), tint = ink)
                }
            }
        }
    }
}

@Composable
private fun PlayerAction(
    label: String,
    modifier: Modifier,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
) {
    val ink = SoundvibeColors.TextPrimary
    Row(
        modifier = modifier.height(48.dp).clip(CircleShape)
            .background(SoundvibeColors.Surface.copy(alpha = 0.82f))
            .clickable(onClick = onClick).padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon()
        Text(label, color = ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
            maxLines = 1, modifier = Modifier.padding(start = 5.dp))
    }
}
