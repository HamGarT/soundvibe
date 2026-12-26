package com.hamgar.soundvibe.feature.nowplaying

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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.Velocity
import com.hamgar.soundvibe.core.common.formatDuration
import com.hamgar.soundvibe.core.designsystem.component.ArtworkFill
import com.hamgar.soundvibe.core.designsystem.component.ArtworkImage
import com.hamgar.soundvibe.core.designsystem.component.BackgroundImage
import com.hamgar.soundvibe.core.designsystem.component.ChevronDown
import com.hamgar.soundvibe.core.designsystem.component.MoreGlyph
import com.hamgar.soundvibe.core.designsystem.component.ShareGlyph
import com.hamgar.soundvibe.core.designsystem.component.isBackdropBlurSupported
import com.hamgar.soundvibe.core.navigation.NowPlayingTab
import com.hamgar.soundvibe.domain.model.artwork
import com.hamgar.soundvibe.feature.nowplaying.lyrics.LyricsTab

@Composable
internal fun LyricsPlayer(
    state: NowPlayingUiState,
    viewModel: NowPlayingViewModel,
    onEditLyrics: () -> Unit,
    onShare: () -> Unit,
    contentPadding: PaddingValues,
) {
    val playback = state.playback
    val artwork = playback.currentSong?.artwork
    val backgroundImagePath = state.backgroundImagePath
    val density = LocalDensity.current
    var trackWidthPx by remember { mutableIntStateOf(0) }
    val dismissDistance = with(LocalDensity.current) { 72.dp.toPx() }
    val swipeToClose = remember(viewModel, dismissDistance) {
        object : NestedScrollConnection {
            var dragged = 0f

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput || available.y <= 0f) {
                    dragged = 0f
                    return Offset.Zero
                }
                dragged += available.y
                if (dragged >= dismissDistance) {
                    dragged = 0f
                    viewModel.onTabSelected(NowPlayingTab.SONG)
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                dragged = 0f
                return Velocity.Zero
            }
        }
    }
    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        if (backgroundImagePath != null) {
            BackgroundImage(
                path = backgroundImagePath,
                scrimPercent = state.backgroundScrim,
                frostedStrength = if (isBackdropBlurSupported) state.backgroundFrostedStrength else 0,
            )
        } else if (artwork != null) {
            ArtworkFill(model = artwork, placeholder = {}, modifier = Modifier.fillMaxSize().blur(100.dp))
        }
        Box(
            modifier = Modifier.fillMaxSize().background(
                if (backgroundImagePath == null) {
                    Brush.verticalGradient(
                        0f to Color(0xD916101B),
                        0.35f to Color(0xF209070B),
                        1f to Color.Black,
                    )
                } else {
                    // Lyrics stay white, so dim the app's image without covering it.
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.6f),
                        0.35f to Color.Black.copy(alpha = 0.65f),
                        1f to Color.Black.copy(alpha = 0.8f),
                    )
                },
            ),
        )
        Column(modifier = Modifier.fillMaxSize().nestedScroll(swipeToClose).padding(contentPadding)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 18.dp, bottom = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ArtworkImage(
                    model = artwork,
                    size = 54.dp,
                    cornerRadius = 8.dp,
                    modifier = Modifier.clickable { viewModel.onTabSelected(NowPlayingTab.SONG) },
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        playback.currentSong?.title ?: "Nothing playing",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        playback.currentSong?.artist.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.7f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                ChevronDown(
                    color = Color.White,
                    modifier = Modifier.clickable { viewModel.onTabSelected(NowPlayingTab.SONG) },
                )
                ShareGlyph(size = 25.dp, color = Color.White, modifier = Modifier.clickable(onClick = onShare))
                MoreGlyph(size = 25.dp, color = Color.White, modifier = Modifier.clickable(onClick = viewModel::onMoreClick))
            }
            LyricsTab(onEditLyrics = onEditLyrics, modifier = Modifier.weight(1f))

            val progress = if (playback.durationMs > 0L) {
                (playback.positionMs.toFloat() / playback.durationMs).coerceIn(0f, 1f)
            } else 0f
            val trackWidth = with(density) { trackWidthPx.toDp() }
            val filledWidth = trackWidth * progress
            Box(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 42.dp).padding(top = 12.dp).height(24.dp)
                    .onSizeChanged { trackWidthPx = it.width }
                    .pointerInput(playback.durationMs) {
                        detectTapGestures { offset ->
                            if (trackWidthPx > 0) {
                                viewModel.onSeekTo((offset.x / trackWidthPx * playback.durationMs).toLong())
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
                Box(Modifier.fillMaxWidth().height(2.dp).background(Color.White.copy(alpha = 0.3f), CircleShape))
                Box(Modifier.size(width = filledWidth, height = 2.dp).background(Color.White, CircleShape))
                Box(Modifier.offset(x = filledWidth - 4.dp).size(8.dp).background(Color.White, CircleShape))
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 42.dp, end = 42.dp, bottom = 24.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(formatDuration(playback.positionMs), color = Color.White.copy(alpha = 0.75f), fontSize = 12.sp)
                Text(formatDuration(playback.durationMs), color = Color.White.copy(alpha = 0.75f), fontSize = 12.sp)
            }
        }
    }
}
