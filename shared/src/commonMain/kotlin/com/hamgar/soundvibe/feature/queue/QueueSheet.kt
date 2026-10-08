package com.hamgar.soundvibe.feature.queue

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hamgar.soundvibe.core.common.formatDuration
import com.hamgar.soundvibe.core.designsystem.component.ScrimBackdrop
import com.hamgar.soundvibe.core.designsystem.component.ArtworkImage
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.domain.model.Queue
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.model.artwork

private val SheetCorner = 22.dp

/** Tall enough for four rows and a header before it starts scrolling, which is where the
 *  design's own mock stops. */
private val SheetMaxHeight = 460.dp

/** Long enough to read as a movement, short enough not to sit between taps. */
internal const val SheetTransitionMillis = 260

/**
 * Up-next sheet. Deliberately a plain composable rather than its own ViewModel — the
 * queue it renders is already owned by
 * [com.hamgar.soundvibe.feature.nowplaying.NowPlayingViewModel], which is also who
 * decides visibility (see [com.hamgar.soundvibe.feature.nowplaying.NowPlayingUiState.isQueueSheetVisible]).
 */
@Composable
fun QueueSheet(
    visible: Boolean,
    queue: Queue,
    onItemClick: (index: Int) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize()) {
        // Scrim. Clickable with no ripple concern here because it is a dismiss target rather
        // than a control — the whole point is that it looks like nothing.
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(SheetTransitionMillis)),
            exit = fadeOut(tween(SheetTransitionMillis)),
            modifier = Modifier.matchParentSize(),
        ) {
            ScrimBackdrop(onDismiss = onDismiss, alpha = 0.55f)
        }

        // Slides its own full height, so it starts entirely off-screen and arrives at rest —
        // the panel is pulled up from the edge rather than fading in where it lands.
        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically(tween(SheetTransitionMillis, easing = FastOutSlowInEasing)) { it },
            exit = slideOutVertically(tween(SheetTransitionMillis, easing = FastOutSlowInEasing)) { it },
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = SheetMaxHeight)
                // `0 -12px 34px rgba(0,0,0,.5)` — cast *upward*, so the sheet reads as
                // sitting above the page rather than cut into it.
                .dropShadow(
                    shape = RoundedCornerShape(topStart = SheetCorner, topEnd = SheetCorner),
                    shadow = Shadow(
                        radius = 34.dp,
                        color = Color.Black,
                        offset = DpOffset(0.dp, (-12).dp),
                        alpha = 0.5f,
                    ),
                )
                .clip(RoundedCornerShape(topStart = SheetCorner, topEnd = SheetCorner))
                .background(SoundvibeColors.Surface)
                // After the fill, so the surface reaches the physical edge and only the
                // content is held clear of the navigation bar.
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)),
        ) {
            // Grab handle. Purely a signal that the sheet is a sheet — dragging is not
            // wired, matching the player's overflow sheet.
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(top = 14.dp, bottom = 16.dp)
                    .size(width = 44.dp, height = 4.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(SoundvibeColors.Overlay.copy(alpha = 0.18f)),
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 22.dp, end = 22.dp, bottom = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Text(
                    text = "Up next",
                    style = MaterialTheme.typography.titleMedium,
                    color = SoundvibeColors.TextPrimary,
                )
                Text(
                    text = "CLOSE",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = SoundvibeColors.TextSecondary,
                    modifier = Modifier.clickable(onClick = onDismiss),
                )
            }

            LazyColumn(
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 30.dp),
            ) {
                itemsIndexed(queue.items, key = { _, song -> song.id }) { index, song ->
                    QueueRow(
                        song = song,
                        isCurrent = index == queue.currentIndex,
                        onClick = { onItemClick(index) },
                    )
                }
            }
        }
        }
    }
}

@Composable
private fun QueueRow(
    song: Song,
    isCurrent: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            // The playing row is marked three ways at once — a tinted bed, the accent, and a
            // heavier weight — because any one of them alone is easy to miss in a list of
            // near-identical rows.
            .background(if (isCurrent) SoundvibeColors.Overlay.copy(alpha = 0.06f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 11.dp),
        horizontalArrangement = Arrangement.spacedBy(13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ArtworkImage(model = song.artwork, size = 42.dp, cornerRadius = 8.dp)

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = 15.sp,
                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                ),
                color = if (isCurrent) SoundvibeColors.Accent else SoundvibeColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = song.artist,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                color = SoundvibeColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
        }

        Text(
            text = formatDuration(song.durationMs),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp, letterSpacing = 0.sp),
            color = SoundvibeColors.TextSecondary,
        )
    }
}
