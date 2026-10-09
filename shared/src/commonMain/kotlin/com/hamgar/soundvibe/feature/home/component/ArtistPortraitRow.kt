package com.hamgar.soundvibe.feature.home.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hamgar.soundvibe.core.designsystem.component.ArtworkImage
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.domain.model.SongArtwork

/** The round portrait, and the column width every card holds whether or not its name wraps. */
private val ArtistAvatarSize = 84.dp
private val ArtistCardWidth = 96.dp

/**
 * A shelf of round artist portraits with a name and a line under each.
 *
 * Generic over the item so Home's two artist shelves — the listener's own most-played and
 * YouTube Music's worldwide chart — share one row rather than two near-identical ones. The
 * caller supplies what to show and what a tap does; nothing here knows which shelf it is.
 *
 * Circles because they are people, not records — the same cue the search results use for an
 * artist. A blank caption drops its line rather than leaving the empty gap a missing album
 * would.
 */
@Composable
fun <T> ArtistPortraitRow(
    artists: List<T>,
    key: (T) -> Any,
    name: (T) -> String,
    artwork: (T) -> SongArtwork?,
    caption: (T) -> String,
    onClick: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        items(artists, key = key) { artist ->
            Column(
                modifier = Modifier
                    .width(ArtistCardWidth)
                    .clickable { onClick(artist) },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                ArtworkImage(
                    model = artwork(artist),
                    size = ArtistAvatarSize,
                    cornerRadius = ArtistAvatarSize / 2,
                )
                Text(
                    text = name(artist),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = SoundvibeColors.TextPrimary,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 8.dp),
                )
                val line = caption(artist)
                if (line.isNotBlank()) {
                    Text(
                        text = line,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = SoundvibeColors.TextSecondary,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
        }
    }
}
