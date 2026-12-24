package com.hamgar.soundvibe.feature.onlinemusic

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material3.Icon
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
import com.hamgar.soundvibe.core.common.formatDuration
import com.hamgar.soundvibe.core.designsystem.component.ArtworkImage
import com.hamgar.soundvibe.core.designsystem.component.PlaylistAddGlyph
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.model.artwork

private val TrackArtSize = 40.dp

/**
 * One row of an online album or artist page.
 *
 * Built to match [com.hamgar.soundvibe.feature.albums.detail.AlbumDetailScreen]'s row — number,
 * sleeve, title, artist, duration — so a page reached by search and a page reached from the
 * library read as the same kind of list. Two differences, both honest to the source: the
 * duration is hidden when the search never carried one (a result is 0ms until it plays), and the
 * trailing button files the track into a crate, which for an internet track is the one action
 * that makes it survive the screen.
 */
@Composable
fun OnlineTrackRow(
    position: Int,
    song: Song,
    isCurrent: Boolean,
    onClick: () -> Unit,
    onAddToPlaylist: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = OnlinePageMargin, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = position.toString(),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    letterSpacing = 0.sp,
                ),
                color = SoundvibeColors.TextMuted,
                // Fixed, so two-digit numbers do not shunt every title right of the ones above.
                modifier = Modifier.width(20.dp),
            )
            ArtworkImage(model = song.artwork, size = TrackArtSize, cornerRadius = 8.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    // The accent is the whole marker for the playing row — no icon, no bar.
                    color = if (isCurrent) SoundvibeColors.Accent else SoundvibeColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = song.artist,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = SoundvibeColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            // Online durations are unknown until playback resolves the stream, so an unrpelayed
            // result shows no figure rather than a false 0:00.
            if (song.durationMs > 0) {
                Text(
                    text = formatDuration(song.durationMs),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        letterSpacing = 0.sp,
                    ),
                    color = SoundvibeColors.TextMuted,
                )
            }
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onAddToPlaylist),
                contentAlignment = Alignment.Center,
            ) {
                //PlaylistAddGlyph(size = 18.dp, color = SoundvibeColors.TextSecondary)
                Icon(Icons.AutoMirrored.Outlined.PlaylistAdd, null, Modifier.size(18.dp), tint = SoundvibeColors.TextSecondary)
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = OnlinePageMargin)
                .height(1.dp)
                .background(SoundvibeColors.Overlay.copy(alpha = 0.05f)),
        )
    }
}
