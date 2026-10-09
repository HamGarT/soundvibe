package com.hamgar.soundvibe.core.designsystem.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.domain.model.OnlineSearchRow
import com.hamgar.soundvibe.domain.model.SongArtwork
import com.hamgar.soundvibe.domain.model.artwork

/**
 * One internet search result: artwork, title, second line — and nothing the response did not
 * know.
 *
 * Shared between the search screen's results and a discovery category page, which render the
 * same union of rows. The artwork is the response's own thumbnail, not a constructed one:
 * cover art and video stills arrive already square or content-cropped for a row box, and an
 * artist row arrives as a circle — which is what [OnlineSearchRow.isCircleThumb] turns the
 * radius into. Deliberately not
 * [com.hamgar.soundvibe.feature.songs.component.SongListRow]: that row's second line is the
 * *album* and its third the format, and an online row has no album, no file size and an
 * unknown container until it plays.
 */
@Composable
fun OnlineResultRow(
    row: OnlineSearchRow,
    isCurrent: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onShowActions: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 11.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The response's thumbnail when it had one; a track's own art is the fallback for
        // the rows a fixture gives none.
        val artworkModel = row.thumbUrl?.let { SongArtwork(songUri = it) }
            ?: (row as? OnlineSearchRow.Track)?.song?.artwork
        ArtworkImage(
            model = artworkModel,
            size = 46.dp,
            cornerRadius = if (row.isCircleThumb) 23.dp else 9.dp,
        )

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = row.title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = if (isCurrent) SoundvibeColors.Accent else SoundvibeColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = row.subtitle,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                color = SoundvibeColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
        }

        // Only a track has a ⋮ menu — a page row has no Song to act on — so only tracks get
        // the button. The 34dp circle keeps the hit target honest without crowding the row's
        // 46dp artwork.
        if (onShowActions != null) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onShowActions)
                    .padding(6.dp),
                contentAlignment = Alignment.Center,
            ) {
                MoreGlyph(
                    modifier = Modifier.fillMaxSize(),
                    color = SoundvibeColors.TextSecondary,
                )
            }
        }
    }
}
