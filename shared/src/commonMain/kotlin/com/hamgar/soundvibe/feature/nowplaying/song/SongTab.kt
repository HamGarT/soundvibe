package com.hamgar.soundvibe.feature.nowplaying.song

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode as AnimationRepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.hamgar.soundvibe.core.common.formatDuration
import com.hamgar.soundvibe.domain.model.PlaybackState
import com.hamgar.soundvibe.domain.model.Queue
import com.hamgar.soundvibe.domain.model.RepeatMode

/**
 * The turntable itself: spinning record, title/artist/album, seek bar, and transport
 * controls. This is a functional placeholder — the plinth, tonearm, platter hardware,
 * and drag-and-drop cover slot described in the design spec belong in
 * [com.hamgar.soundvibe.feature.nowplaying.component] once there is real artwork/motion
 * design to implement against.
 */
@Composable
fun SongTab(
    playback: PlaybackState,
    isHiRes: Boolean,
    queue: Queue,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onShuffleToggled: () -> Unit,
    onRepeatModeCycled: () -> Unit,
    onQueueClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val song = playback.currentSong

    Column(
        modifier = modifier.fillMaxWidth().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Turntable(isPlaying = playback.isPlaying)

        Text(
            text = song?.title ?: "Nothing playing",
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 24.dp),
        )
        Text(
            text = song?.artist.orEmpty(),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (isHiRes) {
            Text(
                text = "HI-RES",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        song?.album?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Slider(
            value = playback.positionMs.toFloat(),
            onValueChange = { onSeekTo(it.toLong()) },
            valueRange = 0f..playback.durationMs.coerceAtLeast(1L).toFloat(),
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatDuration(playback.positionMs), style = MaterialTheme.typography.labelSmall)
            Text(formatDuration(playback.durationMs), style = MaterialTheme.typography.labelSmall)
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlyphButton(glyph = repeatGlyph(queue.repeatMode), onClick = onRepeatModeCycled)
            GlyphButton(glyph = "⏮", onClick = onSkipPrevious)
            GlyphButton(
                glyph = if (playback.isPlaying) "⏸" else "▶",
                onClick = onTogglePlayPause,
                emphasized = true,
            )
            GlyphButton(glyph = "⏭", onClick = onSkipNext)
            GlyphButton(glyph = "☰", onClick = onQueueClick)
        }
        GlyphButton(
            glyph = if (queue.shuffle) "🔀 on" else "🔀",
            onClick = onShuffleToggled,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

@Composable
private fun SpinningRecord(isPlaying: Boolean, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "record-spin")
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 3000, easing = LinearEasing), AnimationRepeatMode.Restart),
        label = "record-rotation",
    )
    Box(
        modifier = modifier
            .fillMaxWidth(0.7f)
            .aspectRatio(1f)
            .rotate(if (isPlaying) rotation else 0f)
            .background(MaterialTheme.colorScheme.inverseSurface, CircleShape),
    )
}

@Composable
private fun GlyphButton(
    glyph: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    emphasized: Boolean = false,
) {
    IconButton(onClick = onClick, modifier = modifier) {
        Text(
            text = glyph,
            style = if (emphasized) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleLarge,
        )
    }
}

private fun repeatGlyph(mode: RepeatMode): String = when (mode) {
    RepeatMode.OFF -> "🔁"
    RepeatMode.ALL -> "🔁 all"
    RepeatMode.ONE -> "🔂 one"
}
