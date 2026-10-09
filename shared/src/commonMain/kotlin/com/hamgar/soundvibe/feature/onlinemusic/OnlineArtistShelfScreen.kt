package com.hamgar.soundvibe.feature.onlinemusic

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hamgar.soundvibe.core.designsystem.component.LocalMiniPlayerInset
import com.hamgar.soundvibe.core.designsystem.component.ScreenHeader
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.domain.model.OnlineSearchRow
import com.hamgar.soundvibe.feature.discovery.component.MediaCard
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * An artist shelf's full list — the albums or singles behind a "See all".
 *
 * The same [MediaCard] the shelf on the artist page draws, laid out as a grid: opening this page
 * is asking for the whole list the shelf previewed, so the cards stay recognisable and only the
 * arranging changes. A release opens its own page exactly as it does from the shelf. The three
 * states live here rather than on the artist page — the fetch, the empty answer and the failure
 * belong to the page that is about them.
 */
@Composable
fun OnlineArtistShelfScreen(
    source: OnlineArtistShelfSource,
    title: String,
    onBack: () -> Unit,
    onOpenRelease: (OnlineSearchRow.Collection) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: OnlineArtistShelfViewModel = koinViewModel(
        key = source.toString(),
        parameters = { parametersOf(source) },
    ),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Column(modifier = modifier.fillMaxSize()) {
        ScreenHeader(title = title, onBack = onBack)

        when {
            uiState.isLoading -> CenteredBox { CircularProgressIndicator() }

            uiState.hasError -> CenteredBox {
                RetryMessage(onRetry = viewModel::onRetry)
            }

            uiState.releases.isEmpty() -> CenteredBox {
                Text(
                    text = "Nothing to show here right now.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SoundvibeColors.TextSecondary,
                    textAlign = TextAlign.Center,
                )
            }

            else -> LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 132.dp),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = OnlinePageMargin,
                    end = OnlinePageMargin,
                    top = 18.dp,
                    bottom = 24.dp + LocalMiniPlayerInset.current,
                ),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                items(uiState.releases, key = { it.id }) { release ->
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        MediaCard(
                            title = release.title,
                            subtitle = release.subtitle,
                            thumbUrl = release.thumbUrl,
                            onClick = { onOpenRelease(release) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RetryMessage(onRetry: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = "Couldn't load this list. Check your connection and try again.",
            style = MaterialTheme.typography.bodyMedium,
            color = SoundvibeColors.TextSecondary,
            textAlign = TextAlign.Center,
        )
        Text(
            text = "TRY AGAIN",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = SoundvibeColors.Accent,
            modifier = Modifier
                .padding(top = 14.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onRetry)
                .padding(horizontal = 16.dp, vertical = 10.dp),
        )
    }
}

@Composable
private fun CenteredBox(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier.fillMaxWidth().height(220.dp),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}
