package com.hamgar.soundvibe.feature.topsongs.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hamgar.soundvibe.core.designsystem.component.ArtworkImage
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.domain.model.SongPlayStats
import com.hamgar.soundvibe.domain.model.artwork

/**
 * One entry in the ranking: position, cover, title and album over a share bar, then play count
 * and trend.
 *
 * The bar is the track's plays measured against the number one's, so the top row is always
 * full and every row below reads as how far off the lead it is. The percentage itself is never
 * printed — the bar is the comparison, and a number beside a play count would be two ways of
 * saying the same thing.
 */
@Composable
fun RankedSongRow(
    rank: Int,
    stats: SongPlayStats,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = rank.toString(),
            style = MaterialTheme.typography.titleSmall,
            color = if (rank <= 3) SoundvibeColors.Accent else SoundvibeColors.TextMuted,
            modifier = Modifier.width(22.dp),
        )

        ArtworkImage(model = stats.song.artwork, size = 68.dp, cornerRadius = 10.dp)

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stats.song.title,
                style = MaterialTheme.typography.titleSmall,
                color = SoundvibeColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stats.song.album.ifBlank { stats.song.artist },
                style = MaterialTheme.typography.bodySmall,
                color = SoundvibeColors.TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
            ShareBar(
                share = stats.shareOfLeader,
                isLeader = rank == 1,
                modifier = Modifier.padding(top = 7.dp),
            )
        }

        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = stats.playCount.toString(),
                style = MaterialTheme.typography.labelMedium,
                color = SoundvibeColors.TextPrimary,
                textAlign = TextAlign.End,
            )
            Text(
                text = trendLabel(stats.trendDelta),
                style = MaterialTheme.typography.labelSmall,
                color = trendColor(stats.trendDelta),
                modifier = Modifier.padding(top = 3.dp),
            )
        }
    }
}

/**
 * The lead bar: a filled portion over a dim full-width track, so the gap to the top of the
 * list is as visible as the score itself.
 *
 * Only the leader's fill takes the accent. Everything below it is a muted wash of the same
 * shape, which is what lets the eye find the number one down a scrolling list without reading
 * a single figure — if every bar were accented, the colour would say nothing.
 */
@Composable
private fun ShareBar(share: Float, isLeader: Boolean, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(2.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(3.dp)
            .background(SoundvibeColors.Overlay.copy(alpha = 0.10f), shape),
    ) {
        Box(
            modifier = Modifier
                // A floor, so a track sitting far behind the leader still shows something
                // rather than an apparently empty row.
                .fillMaxWidth(share.coerceIn(0.04f, 1f))
                .height(3.dp)
                .background(
                    if (isLeader) SoundvibeColors.Accent else SoundvibeColors.Overlay.copy(alpha = 0.5f),
                    shape,
                ),
        )
    }
}

@Composable
private fun trendColor(delta: Int): Color = when {
    delta > 0 -> SoundvibeColors.Accent
    delta < 0 -> MaterialTheme.colorScheme.error
    else -> SoundvibeColors.TextMuted
}

/**
 * The trend, as a signed count of plays against the previous period: `+12`, `−3`, or an em
 * dash for no change.
 *
 * A signed number rather than an arrow and a magnitude — "+12" is read as one token, where
 * "▲12" makes the reader combine two. The minus is U+2212, not a hyphen, so it sits at the
 * same width and height as the plus in the monospace face.
 */
private fun trendLabel(delta: Int): String = when {
    delta > 0 -> "+$delta"
    delta < 0 -> "−${-delta}"
    else -> "—"
}
