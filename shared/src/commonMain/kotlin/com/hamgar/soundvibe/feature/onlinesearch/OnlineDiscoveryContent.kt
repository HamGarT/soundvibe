package com.hamgar.soundvibe.feature.onlinesearch

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hamgar.soundvibe.core.designsystem.component.FilterPill
import com.hamgar.soundvibe.core.designsystem.component.LocalMiniPlayerInset
import com.hamgar.soundvibe.core.designsystem.component.SectionHeader
import com.hamgar.soundvibe.domain.model.DiscoveryCatalog
import com.hamgar.soundvibe.domain.model.DiscoveryCategory
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.feature.discovery.component.CategoryTile
import com.hamgar.soundvibe.feature.home.component.RecentlyPlayedCarousel

/** The page gutter, matching the rest of the search screen. */
private val PageMargin = 22.dp

/**
 * What the search screen shows before a query is typed: what was searched for, what was just
 * played, and a wall of genres and moods to browse.
 *
 * A page of doors rather than an empty field. Each section is hidden when it has nothing to
 * show — a first launch has no history and no plays, so it opens straight onto the grid, which
 * is the one section that is always there. Tapping a recent search fills the field above (the
 * results then replace this page); tapping a category opens its page.
 */
@Composable
fun OnlineDiscoveryContent(
    recentSearches: List<String>,
    recentlyPlayed: List<Song>,
    currentSongId: String?,
    isPlaying: Boolean,
    onRecentSearch: (String) -> Unit,
    onClearRecentSearches: () -> Unit,
    onSongClick: (Song) -> Unit,
    onOpenCategory: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = 16.dp,
            bottom = 24.dp + LocalMiniPlayerInset.current,
        ),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (recentSearches.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Recent searches",
                    actionLabel = "Clear",
                    onActionClick = onClearRecentSearches,
                    modifier = Modifier.padding(horizontal = PageMargin),
                )
            }
            item {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    contentPadding = PaddingValues(horizontal = PageMargin),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(recentSearches, key = { it }) { query ->
                        FilterPill(
                            label = query,
                            isSelected = false,
                            onClick = { onRecentSearch(query) },
                            labelStyle = MaterialTheme.typography.titleSmall,
                        )
                    }
                }
            }
        }


        item {
            SectionHeader(
                title = "Genres",
                modifier = Modifier
                    .padding(horizontal = PageMargin)
                    .padding(top = 10.dp, bottom = 4.dp),
            )
        }
        item { CategoryGrid(DiscoveryCatalog.genres, onOpenCategory) }

        item {
            SectionHeader(
                title = "Moods & moments",
                modifier = Modifier
                    .padding(horizontal = PageMargin)
                    .padding(top = 16.dp, bottom = 4.dp),
            )
        }
        item { CategoryGrid(DiscoveryCatalog.moods, onOpenCategory) }
    }
}

/**
 * A responsive grid of category tiles, built as chunked rows rather than a nested lazy grid —
 * a `LazyVerticalGrid` cannot live inside a `LazyColumn`, and the catalog is small enough to
 * lay out eagerly. The column count follows the available width, so a phone gets two and a
 * tablet more, and the final short row is padded with empty weights so its tiles keep their
 * size instead of stretching.
 */
@Composable
private fun CategoryGrid(
    categories: List<DiscoveryCategory>,
    onOpenCategory: (String) -> Unit,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth().padding(horizontal = PageMargin)) {
        val columns = (maxWidth / 170.dp).toInt().coerceIn(2, 4)
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            categories.chunked(columns).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { category ->
                        CategoryTile(
                            category = category,
                            onClick = { onOpenCategory(category.id) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    repeat(columns - row.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}
