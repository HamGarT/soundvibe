package com.hamgar.soundvibe.feature.queue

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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hamgar.soundvibe.core.designsystem.component.ArtworkImage
import com.hamgar.soundvibe.core.designsystem.component.ChevronDown
import com.hamgar.soundvibe.core.designsystem.component.PlusGlyph
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.domain.model.Queue
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.model.artwork

internal const val SheetTransitionMillis = 260

@Composable
fun QueueSheet(
    visible: Boolean,
    queue: Queue,
    relatedTracks: List<Song>,
    onItemClick: (index: Int) -> Unit,
    onRelatedClick: (Song) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically(tween(SheetTransitionMillis, easing = FastOutSlowInEasing)) { it },
            exit = slideOutVertically(tween(SheetTransitionMillis, easing = FastOutSlowInEasing)) { it },
            modifier = Modifier.matchParentSize(),
        ) {
            val page = SoundvibeColors.Page
            val queuedIds = queue.items.map(Song::id).toSet()
            val suggestions = relatedTracks.filter { it.id !in queuedIds }
            val next = queue.items.withIndex().filter { it.index > queue.currentIndex }
            Box(modifier = Modifier.fillMaxSize().background(page)) {
                Box(
                    modifier = Modifier.fillMaxWidth().height(270.dp)
                        .background(Brush.verticalGradient(listOf(SoundvibeColors.Accent.copy(alpha = 0.19f), page))),
                )
                Column(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 22.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        ChevronDown(
                            size = 26.dp,
                            color = SoundvibeColors.TextPrimary,
                            modifier = Modifier.clickable(onClick = onDismiss),
                        )
                        Text(
                            "QUEUE",
                            style = MaterialTheme.typography.headlineMedium.copy(fontSize = 28.sp, fontWeight = FontWeight.Black),
                            color = SoundvibeColors.TextPrimary,
                        )
                    }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 30.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        queue.currentSong?.let { song ->
                            item(key = "current") {
                                Text(
                                    "PLAYING NOW",
                                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.5.sp),
                                    color = SoundvibeColors.TextSecondary,
                                    modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
                                )
                                QueueTrack(
                                    song = song,
                                    modifier = Modifier.background(SoundvibeColors.Surface, RoundedCornerShape(18.dp)),
                                    highlighted = true,
                                )
                            }
                        }
                        item(key = "upcoming-title") {
                            Text(
                                "Coming up · ${next.size}",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = SoundvibeColors.TextPrimary,
                                modifier = Modifier.padding(start = 4.dp, top = 26.dp, bottom = 6.dp),
                            )
                        }
                        if (next.isEmpty()) {
                            item(key = "empty") {
                                Text("Nothing else is queued yet.", color = SoundvibeColors.TextSecondary,
                                    modifier = Modifier.padding(start = 4.dp, bottom = 6.dp))
                            }
                        }
                        itemsIndexed(next, key = { _, item -> "queued-${item.index}-${item.value.id}" }) { _, item ->
                            QueueTrack(song = item.value, onClick = { onItemClick(item.index) })
                        }
                        if (suggestions.isNotEmpty()) {
                            item(key = "suggestions-title") {
                                Text(
                                    "Discover next",
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = SoundvibeColors.TextPrimary,
                                    modifier = Modifier.padding(start = 4.dp, top = 28.dp, bottom = 4.dp),
                                )
                                Text("YouTube Music picks · tap to add", color = SoundvibeColors.TextSecondary,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(start = 4.dp, bottom = 8.dp))
                            }
                            itemsIndexed(suggestions, key = { _, song -> "suggested-${song.id}" }) { _, song ->
                                QueueTrack(song = song, onClick = { onRelatedClick(song) }, showAdd = true)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QueueTrack(
    song: Song,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    showAdd: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
            .then(if (onClick == null) Modifier else Modifier.clickable(onClick = onClick))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ArtworkImage(model = song.artwork, size = if (highlighted) 64.dp else 52.dp, cornerRadius = 10.dp)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                song.title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = if (highlighted) SoundvibeColors.Accent else SoundvibeColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(song.artist, style = MaterialTheme.typography.bodyMedium,
                color = SoundvibeColors.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (showAdd) PlusGlyph(size = 20.dp, color = SoundvibeColors.Accent)
    }
}
