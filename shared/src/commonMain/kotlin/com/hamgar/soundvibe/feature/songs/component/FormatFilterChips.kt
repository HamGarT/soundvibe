package com.hamgar.soundvibe.feature.songs.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.domain.model.AudioFormat

/**
 * ALL / FLAC / MP3 / WAV / M4A pills. `null` is the "ALL" entry, matching
 * [com.hamgar.soundvibe.feature.songs.SongsUiState.formatFilter] where null means unfiltered.
 *
 * Scrolls horizontally so adding a format later does not force the row to wrap.
 */
@Composable
fun FormatFilterChips(
    selected: AudioFormat?,
    onSelected: (AudioFormat?) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    // OTHER is excluded: it is a parse fallback, not a format a user would filter by.
    val formats: List<AudioFormat?> = listOf(null) + AudioFormat.entries.filter { it != AudioFormat.OTHER }

    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(formats, key = { it?.name ?: "ALL" }) { format ->
            FilterPill(
                label = format?.label ?: "ALL",
                isSelected = format == selected,
                onClick = { onSelected(format) },
            )
        }
    }
}

@Composable
private fun FilterPill(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(20.dp)
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = if (isSelected) SoundvibeColors.Accent else SoundvibeColors.TextSecondary,
        modifier = modifier
            .background(
                color = if (isSelected) {
                    SoundvibeColors.Accent.copy(alpha = 0.14f)
                } else {
                    SoundvibeColors.Overlay.copy(alpha = 0.04f)
                },
                shape = shape,
            )
            .border(
                width = 1.dp,
                color = if (isSelected) {
                    SoundvibeColors.Accent.copy(alpha = 0.5f)
                } else {
                    // Lifted from .10 to .16: a tenth of black on white is far fainter than a
                    // tenth of white on near-black, so the unselected outline all but vanished
                    // on the light scheme.
                    SoundvibeColors.Overlay.copy(alpha = 0.16f)
                },
                shape = shape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
    )
}
