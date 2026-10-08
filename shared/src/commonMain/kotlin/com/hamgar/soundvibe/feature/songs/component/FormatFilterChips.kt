package com.hamgar.soundvibe.feature.songs.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hamgar.soundvibe.core.designsystem.component.FilterPill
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
