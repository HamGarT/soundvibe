package com.hamgar.soundvibe.feature.onlinesearch

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hamgar.soundvibe.core.designsystem.component.FilterPill
import com.hamgar.soundvibe.core.designsystem.component.LocalMiniPlayerInset
import com.hamgar.soundvibe.core.designsystem.component.SectionHeader
import com.hamgar.soundvibe.domain.model.DiscoveryCatalog
import com.hamgar.soundvibe.domain.model.DiscoveryCategory
import com.hamgar.soundvibe.feature.discovery.component.CategoryTile

/** The page gutter, matching the rest of the search screen. */
private val PageMargin = 22.dp

/**
 * Recent searches, genres, and moods shown before a query is typed.
 */
@Composable
fun OnlineDiscoveryContent(
    recentSearches: List<String>,
    onRecentSearch: (String) -> Unit,
    onClearRecentSearches: () -> Unit,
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

@Composable
private fun CategoryGrid(
    categories: List<DiscoveryCategory>,
    onOpenCategory: (String) -> Unit,
) {
    Box(
        modifier = Modifier.fillMaxWidth().padding(horizontal = PageMargin),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier.widthIn(max = 480.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            repeat(2) { columnIndex ->
                Column(
                    modifier = Modifier.weight(1f)
                        .padding(top = if (columnIndex == 0) 0.dp else 18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    categories.forEachIndexed { index, category ->
                        if (index % 2 == columnIndex) {
                            CategoryTile(
                                category = category,
                                variant = index % 6,
                                onClick = { onOpenCategory(category.id) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }
    }
}
