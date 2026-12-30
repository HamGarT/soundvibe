package com.hamgar.soundvibe.feature.home.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hamgar.soundvibe.core.designsystem.component.OnlineResultRow
import com.hamgar.soundvibe.core.designsystem.component.SectionHeader
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.domain.model.OnlineSearchRow
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.feature.home.HomeRecommendations

private enum class RecommendationPage(val title: String) {
    Songs("Songs"),
    Playlists("Playlists"),
    Albums("Albums"),
}

internal fun LazyListScope.homeRecommendations(
    recommendations: HomeRecommendations,
    currentSongId: String?,
    pageMargin: Dp,
    onRetry: () -> Unit,
    onPlay: (List<OnlineSearchRow.Track>, Int) -> Unit,
    onPlayNext: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onOpenCollection: (OnlineSearchRow.Collection) -> Unit,
) {
    if (recommendations.isLoading) {
        item(key = "online-recommendations-loading") {
            Box(modifier = Modifier.padding(horizontal = pageMargin, vertical = 12.dp)) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp))
            }
        }
        return
    }
    if (recommendations.isEmpty) {
        item(key = "online-recommendations-unavailable") {
            Text(
                text = "YouTube Music recommendations couldn't load.",
                style = MaterialTheme.typography.bodyMedium,
                color = SoundvibeColors.TextSecondary,
                modifier = Modifier.padding(horizontal = pageMargin),
            )
            TextButton(onClick = onRetry, modifier = Modifier.padding(horizontal = pageMargin)) {
                Text("Retry")
            }
        }
        return
    }

    item(key = "online-recommendations-sections") {
        RecommendationSectionCarousel(
            recommendations = recommendations,
            currentSongId = currentSongId,
            pageMargin = pageMargin,
            onPlay = onPlay,
            onPlayNext = onPlayNext,
            onAddToQueue = onAddToQueue,
            onOpenCollection = onOpenCollection,
        )
    }
}

@Composable
private fun RecommendationSectionCarousel(
    recommendations: HomeRecommendations,
    currentSongId: String?,
    pageMargin: Dp,
    onPlay: (List<OnlineSearchRow.Track>, Int) -> Unit,
    onPlayNext: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onOpenCollection: (OnlineSearchRow.Collection) -> Unit,
) {
    val pages = RecommendationPage.entries
    val pager = rememberPagerState { pages.size }
    val songs = recommendations.songs

    Column(modifier = Modifier.padding(top = 20.dp)) {
        HorizontalPager(
            state = pager,
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            // Measure all three short pages so Home's content below them stays put during a swipe.
            beyondViewportPageCount = pages.lastIndex,
        ) { index ->
            val page = pages[index]
            val collections = when (page) {
                RecommendationPage.Songs -> emptyList()
                RecommendationPage.Playlists -> recommendations.playlists
                RecommendationPage.Albums -> recommendations.albums
            }
            val showPlayAll = page == RecommendationPage.Songs && songs.isNotEmpty()
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = pageMargin)) {
                SectionHeader(
                    title = page.title,
                    actionLabel = if (showPlayAll) "Play all" else null,
                    onActionClick = { onPlay(songs, 0) },
                    modifier = Modifier.padding(bottom = 4.dp),
                    titleStyle = MaterialTheme.typography.titleSmall,
                )
                when {
                    showPlayAll -> {
                        songs.forEachIndexed { songIndex, track ->
                            key(track.id) {
                                RecommendedSongRow(
                                    track = track,
                                    isCurrent = track.id == currentSongId,
                                    onClick = { onPlay(songs, songIndex) },
                                    onPlayNext = { onPlayNext(track.song) },
                                    onAddToQueue = { onAddToQueue(track.song) },
                                )
                            }
                        }
                    }
                    collections.isNotEmpty() -> collections.forEach { row ->
                        OnlineResultRow(
                            row = row,
                            isCurrent = false,
                            onClick = { onOpenCollection(row) },
                        )
                    }
                    else -> Text(
                        text = "No recommended ${page.title.lowercase()} right now.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SoundvibeColors.TextSecondary,
                        modifier = Modifier.padding(vertical = 16.dp),
                    )
                }
            }
        }

        val currentPage = pager.currentPage
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp)
                .semantics {
                    contentDescription = "${pages[currentPage].title}, page ${currentPage + 1} of ${pages.size}"
                },
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        ) {
            pages.indices.forEach { index ->
                Box(
                    modifier = Modifier.size(6.dp).clip(CircleShape).background(
                        if (index == currentPage) SoundvibeColors.Accent
                        else SoundvibeColors.TextSecondary.copy(alpha = 0.4f),
                    ),
                )
            }
        }
    }
}

@Composable
private fun RecommendedSongRow(
    track: OnlineSearchRow.Track,
    isCurrent: Boolean,
    onClick: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Box(modifier) {
        OnlineResultRow(
            row = track,
            isCurrent = isCurrent,
            onClick = onClick,
            onShowActions = { menuOpen = true },
        )
        Box(Modifier.align(Alignment.CenterEnd)) {
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(text = { Text("Play next") }, onClick = {
                    menuOpen = false
                    onPlayNext()
                })
                DropdownMenuItem(text = { Text("Add to queue") }, onClick = {
                    menuOpen = false
                    onAddToQueue()
                })
            }
        }
    }
}
