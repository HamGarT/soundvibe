package com.hamgar.soundvibe.feature.songs.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hamgar.soundvibe.core.common.formatDuration
import com.hamgar.soundvibe.core.common.formatStorageSize
import com.hamgar.soundvibe.core.designsystem.component.ArtworkImage
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.domain.model.AudioFormat
import com.hamgar.soundvibe.domain.model.Song

/**
 * A track on the Songs screen: artwork, title, artist, and the quiet monospace file line
 * that treats the song as a file — format, bitrate, size — with the duration trailing.
 *
 * Kept here rather than in the design system because it is noticeably taller and more
 * detailed than the compact [com.hamgar.soundvibe.core.designsystem.component.SongRow] Home
 * uses. Promote it if another screen wants the same shape.
 */
@Composable
fun SongListRow(
    song: Song,
    isCurrent: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ArtworkImage(model = song.albumArtUri, size = 46.dp, cornerRadius = 9.dp)

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.titleSmall,
                color = if (isCurrent) SoundvibeColors.Accent else SoundvibeColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = song.artist,
                style = MaterialTheme.typography.bodySmall,
                color = SoundvibeColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
            FileLine(song = song, modifier = Modifier.padding(top = 4.dp))
        }

        Text(
            text = formatDuration(song.durationMs),
            style = MaterialTheme.typography.labelSmall,
            color = SoundvibeColors.TextSecondary,
        )
    }
}

@Composable
private fun FileLine(song: Song, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = song.format.label,
            style = MaterialTheme.typography.labelSmall,
            // Lossless formats get the accent — the same signal as the HI-RES badge on the
            // player, so scanning the list surfaces them without a separate column.
            color = if (song.format.isLossless) SoundvibeColors.Accent else SoundvibeColors.TextMuted,
        )
        // The scanner does not read bitrate yet, so this is usually absent rather than zero.
        song.bitrateKbps?.let { rate ->
            Text(
                text = "$rate kbps",
                style = MaterialTheme.typography.labelSmall,
                color = SoundvibeColors.TextMuted,
            )
        }
        Text(
            text = formatStorageSize(song.sizeBytes),
            style = MaterialTheme.typography.labelSmall,
            color = SoundvibeColors.TextMuted,
        )
    }
}

private val AudioFormat.isLossless: Boolean
    get() = this == AudioFormat.FLAC || this == AudioFormat.WAV
