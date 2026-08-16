package com.hamgar.soundvibe.feature.songs.component

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hamgar.soundvibe.core.common.formatDuration
import com.hamgar.soundvibe.core.common.formatStorageSize
import com.hamgar.soundvibe.core.designsystem.component.ArtworkImage
import com.hamgar.soundvibe.core.designsystem.component.CheckGlyph
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.domain.model.AudioFormat
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.model.artwork

/**
 * A track on the Songs screen: artwork, title, artist, and the quiet monospace file line
 * that treats the song as a file — format, bitrate, size — with the duration trailing.
 *
 * Kept here rather than in the design system because it is noticeably taller and more
 * detailed than the compact [com.hamgar.soundvibe.core.designsystem.component.SongRow] Home
 * uses. Promote it if another screen wants the same shape.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SongListRow(
    song: Song,
    isCurrent: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isSelected: Boolean = false,
    selectionActive: Boolean = false,
    onLongClick: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            // Tints the whole row, not just the tick. At a glance the eye picks up a band of
            // colour down the list far faster than it picks out five small marks.
            .background(
                if (isSelected) SoundvibeColors.Accent.copy(alpha = 0.10f) else Color.Transparent,
            )
            .padding(horizontal = 4.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            ArtworkImage(model = song.artwork, size = 46.dp, cornerRadius = 9.dp)
            if (selectionActive) {
                SelectionOverlay(isSelected = isSelected)
            }
        }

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

/**
 * The tick over a row's artwork while a selection is open.
 *
 * Covers the artwork rather than sitting beside it, so turning selection on does not reflow
 * every row — the list stays exactly where it was and only the leading square changes.
 * Unselected rows still get the empty ring, which is what tells you the mode is live and that
 * the other rows can be tapped too.
 */
@Composable
private fun SelectionOverlay(isSelected: Boolean) {
    Box(
        modifier = Modifier
            .size(46.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(
                if (isSelected) SoundvibeColors.Accent.copy(alpha = 0.55f) else Color.Black.copy(alpha = 0.45f),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(if (isSelected) SoundvibeColors.Accent else Color.Transparent)
                .border(1.5.dp, Color.White.copy(alpha = if (isSelected) 0f else 0.85f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (isSelected) CheckGlyph(size = 14.dp, color = Color(0xFF0F0F13))
        }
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
        // Absent only for a file with no length or no size to work it out from — see
        // `averageBitrateKbps`. Never rendered as "0 kbps".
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
