package com.hamgar.soundvibe.feature.discovery

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hamgar.soundvibe.core.designsystem.component.LocalMiniPlayerInset
import com.hamgar.soundvibe.core.designsystem.component.ScreenHeader
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.domain.model.DiscoveryCategory
import com.hamgar.soundvibe.domain.model.OnlineSearchRow
import com.hamgar.soundvibe.feature.discovery.component.DiscoveryPageMargin
import com.hamgar.soundvibe.feature.discovery.component.DiscoveryShelf
import com.hamgar.soundvibe.feature.discovery.component.MediaCard
import com.hamgar.soundvibe.feature.discovery.component.categoryColors
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * One discovery category's page: a hero, then a shelf per kind of result the search returned.
 *
 * Opened from a tile on the search screen, so the category's name and line are known before
 * anything is fetched — the hero is whole on the first frame and only the shelves wait on the
 * network. A shelf whose list is empty is not drawn at all, so a category that turned up only
 * playlists shows only playlists.
 *
 * A song plays from here; a collection or artist opens its own page, exactly as the search
 * screen splits the same decision — the fetch, the empty answer and the failure live on the
 * page that is about them.
 */
@Composable
fun DiscoveryCategoryScreen(
    categoryId: String,
    onBack: () -> Unit,
    onOpenAlbum: (OnlineSearchRow.Collection) -> Unit,
    onOpenArtist: (OnlineSearchRow.Artist) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: DiscoveryCategoryViewModel = koinViewModel(
        key = categoryId,
        parameters = { parametersOf(categoryId) },
    ),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Column(modifier = modifier.fillMaxSize()) {
        ScreenHeader(title = "Browse", onBack = onBack)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp + LocalMiniPlayerInset.current),
        ) {
            uiState.category?.let { category ->
                item { CategoryHero(category) }
            }

            when {
                uiState.isLoading -> item { CenteredMessage { CircularProgressIndicator() } }

                uiState.hasError -> item {
                    CenteredMessage {
                        RetryMessage(onRetry = viewModel::onRetry)
                    }
                }

                uiState.isEmpty -> item {
                    CenteredMessage {
                        Text(
                            text = "Nothing to show for this category right now.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SoundvibeColors.TextSecondary,
                            textAlign = TextAlign.Center,
                        )
                    }
                }

                else -> {
                    if (uiState.songs.isNotEmpty()) {
                        item {
                            DiscoveryShelf(title = "Songs") {
                                itemsIndexed(uiState.songs, key = { _, row -> row.id }) { index, row ->
                                    MediaCard(
                                        title = row.song.title,
                                        subtitle = row.song.artist,
                                        thumbUrl = row.thumbUrl,
                                        isCurrent = row.song.id == uiState.currentSongId,
                                        onClick = { viewModel.onSongClick(index) },
                                    )
                                }
                            }
                        }
                    }

                    if (uiState.albums.isNotEmpty()) {
                        item {
                            DiscoveryShelf(title = "Albums") {
                                items(uiState.albums, key = { it.id }) { row ->
                                    MediaCard(
                                        title = row.title,
                                        subtitle = row.subtitle,
                                        thumbUrl = row.thumbUrl,
                                        onClick = { onOpenAlbum(row) },
                                    )
                                }
                            }
                        }
                    }

                    if (uiState.playlists.isNotEmpty()) {
                        item {
                            DiscoveryShelf(title = "Playlists") {
                                items(uiState.playlists, key = { it.id }) { row ->
                                    MediaCard(
                                        title = row.title,
                                        subtitle = row.subtitle,
                                        thumbUrl = row.thumbUrl,
                                        onClick = { onOpenAlbum(row) },
                                    )
                                }
                            }
                        }
                    }

                    if (uiState.artists.isNotEmpty()) {
                        item {
                            DiscoveryShelf(title = "Artists") {
                                items(uiState.artists, key = { it.id }) { row ->
                                    MediaCard(
                                        title = row.title,
                                        subtitle = row.subtitle,
                                        thumbUrl = row.thumbUrl,
                                        isCircle = true,
                                        onClick = { onOpenArtist(row) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * The category's name and line on a wash of its own colour, fading into the page so the first
 * shelf lands on solid ground — the same idea as the album page's backdrop, without a photo.
 */
@Composable
private fun CategoryHero(category: DiscoveryCategory) {
    val (start, end) = categoryColors(category.id)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = DiscoveryPageMargin)
            .padding(top = 18.dp, bottom = 22.dp),
    ) {
        Column {
            Text(
                text = category.title,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp,
                ),
                color = SoundvibeColors.TextPrimary,
            )
            Text(
                text = category.tagline,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
                color = SoundvibeColors.TextSecondary,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

@Composable
private fun RetryMessage(onRetry: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = "Couldn't reach YouTube Music. Check your connection and try again.",
            style = MaterialTheme.typography.bodyMedium,
            color = SoundvibeColors.TextSecondary,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = "TRY AGAIN",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = SoundvibeColors.Accent,
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onRetry)
                .padding(horizontal = 16.dp, vertical = 10.dp),
        )
    }
}

@Composable
private fun CenteredMessage(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 44.dp),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}
