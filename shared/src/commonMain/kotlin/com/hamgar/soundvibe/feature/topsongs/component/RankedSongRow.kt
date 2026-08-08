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

/**
 * One entry in the ranking: position, cover, title and album over a share bar, then play count
 * and trend.
 *
 * The share bar's width is the track's share of all plays in the window, which is why the
 * number itself is not printed — the bar is the comparison, and a percentage next to a play
 * count would be two ways of saying the same thing.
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

        ArtworkImage(model = stats.song.albumArtUri, size = 68.dp, cornerRadius = 10.dp)

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stats.song.title,
                style = MaterialTheme.typography.titleSmall,
                color = SoundvibeColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stats.song.album,
                style = MaterialTheme.typography.bodySmall,
                color = SoundvibeColors.TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
            ShareBar(
                share = stats.shareOfTotal,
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

@Composable
private fun ShareBar(share: Float, modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                // A track can hold 100% of a quiet window, so the floor keeps the bar visible
                // without letting a small share look bigger than it is.
                .fillMaxWidth(share.coerceIn(0.04f, 1f))
                .height(3.dp)
                .background(SoundvibeColors.Accent, RoundedCornerShape(2.dp)),
        )
    }
}

@Composable
private fun trendColor(delta: Int): Color = when {
    delta > 0 -> SoundvibeColors.Accent
    delta < 0 -> MaterialTheme.colorScheme.error
    else -> SoundvibeColors.TextMuted
}

private fun trendLabel(delta: Int): String = when {
    delta > 0 -> "▲$delta"
    delta < 0 -> "▼${-delta}"
    else -> "–"
}
