package com.hamgar.soundvibe.feature.onlinesearch

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hamgar.soundvibe.core.designsystem.component.FilterPill

/**
 * ALL / Songs / Videos / Albums / Artists / Playlists pills over the current results —
 * see [SearchFilter].
 *
 * Scrolls horizontally like the format chips on Songs, for the same reason: the row is a
 * fixed vocabulary today and an open one tomorrow, and wrapping would move the results
 * every time it grew.
 */
@Composable
fun SearchFilterChips(
    selected: SearchFilter,
    onSelected: (SearchFilter) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(SearchFilter.entries, key = { it.name }) { filter ->
            FilterPill(
                label = filter.label,
                isSelected = filter == selected,
                onClick = { onSelected(filter) },
            )
        }
    }
}
