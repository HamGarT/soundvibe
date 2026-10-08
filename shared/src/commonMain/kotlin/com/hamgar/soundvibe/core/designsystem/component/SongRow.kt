package com.hamgar.soundvibe.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hamgar.soundvibe.core.common.formatDuration
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.model.artwork

/**
 * The compact track row on Home's "Recently played" list.
 *
 * Distinct from [com.hamgar.soundvibe.feature.songs.component.SongListRow], which is taller
 * and carries the format/bitrate/size line. This one shows the *album* under the title rather
 * than the artist — the section is about where a track came from, not who made it. An online
 * track does not always carry a release name (search results rarely do), so the line falls
 * back to the artist rather than leaving a blank row under the title.
 *
 * [showDivider] draws the hairline below the row, so the last item in a list can drop it
 * rather than leaving a rule hanging under the section.
 */
@Composable
fun SongRow(
    song: Song,
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showDivider: Boolean = true,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 4.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ArtworkImage(model = song.artwork, size = 46.dp, cornerRadius = 9.dp)

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = if (isPlaying) SoundvibeColors.Accent else SoundvibeColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = song.album.ifBlank { song.artist },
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

        if (showDivider) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(SoundvibeColors.Overlay.copy(alpha = 0.07f)),
            )
        }
    }
}
