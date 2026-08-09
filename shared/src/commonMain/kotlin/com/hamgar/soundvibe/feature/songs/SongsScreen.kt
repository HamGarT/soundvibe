package com.hamgar.soundvibe.feature.songs

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hamgar.soundvibe.core.common.formatStorageSize
import com.hamgar.soundvibe.core.designsystem.component.ScreenHeader
import com.hamgar.soundvibe.core.designsystem.component.SearchGlyph
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.feature.songs.component.FormatFilterChips
import com.hamgar.soundvibe.feature.songs.component.RescanButton
import com.hamgar.soundvibe.feature.songs.component.SongListRow
import org.koin.compose.viewmodel.koinViewModel

/** Page margin, matching the design's 22px gutter. */
private val PageMargin = 22.dp

@Composable
fun SongsScreen(
    currentSongId: String?,
    isPlaying: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    // Not wired: there is no search use case in the domain layer yet. Present so the header
    // matches the design.
    onSearch: () -> Unit = {},
    viewModel: SongsViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Column(modifier = modifier.fillMaxSize()) {
        ScreenHeader(
            title = "Songs",
            onBack = onBack,
            trailing = { SearchGlyph(modifier = Modifier.clickable(onClick = onSearch)) },
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 16.dp, bottom = 24.dp),
        ) {
            item {
                FormatFilterChips(
                    selected = uiState.formatFilter,
                    onSelected = viewModel::onFormatFilterSelected,
                    contentPadding = PaddingValues(horizontal = PageMargin),
                )
            }

            item {
                SummaryRow(
                    songCount = uiState.songs.size,
                    storageUsedBytes = uiState.storageUsedBytes,
                    sortOrder = uiState.sortOrder,
                    onSortToggled = viewModel::onSortToggled,
                    modifier = Modifier
                        .padding(horizontal = PageMargin)
                        .padding(top = 20.dp, bottom = 2.dp),
                )
            }

            when {
                uiState.isLoading -> item { StatusMessage { CircularProgressIndicator() } }

                uiState.permissionDenied -> item {
                    StatusMessage {
                        Text(
                            text = "Soundvibe needs access to your audio files to build your library.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SoundvibeColors.TextSecondary,
                            textAlign = TextAlign.Center,
                        )
                    }
                }

                uiState.songs.isEmpty() -> item {
                    StatusMessage {
                        Text(
                            text = "No audio files found on this device yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SoundvibeColors.TextSecondary,
                            textAlign = TextAlign.Center,
                        )
                    }
                }

                else -> items(uiState.songs, key = Song::id) { song ->
                    Column(modifier = Modifier.padding(horizontal = PageMargin)) {
                        SongListRow(
                            song = song,
                            isCurrent = song.id == currentSongId && isPlaying,
                            onClick = { viewModel.onSongClick(song) },
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(SoundvibeColors.Overlay.copy(alpha = 0.07f)),
                        )
                    }
                }
            }

            item {
                RescanButton(
                    isRescanning = uiState.isRescanning,
                    onClick = viewModel::onRescanClick,
                    modifier = Modifier
                        .padding(horizontal = PageMargin)
                        .padding(top = 20.dp),
                )
            }
        }
    }
}

@Composable
private fun SummaryRow(
    songCount: Int,
    storageUsedBytes: Long,
    sortOrder: SongSortOrder,
    onSortToggled: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom,
    ) {
        Text(
            text = "$songCount SONGS · ${formatStorageSize(storageUsedBytes).uppercase()}",
            style = MaterialTheme.typography.labelSmall,
            color = SoundvibeColors.TextSecondary,
        )
        Text(
            text = sortOrder.name,
            style = MaterialTheme.typography.labelSmall,
            color = SoundvibeColors.Accent,
            modifier = Modifier.clickable(onClick = onSortToggled),
        )
    }
}

@Composable
private fun StatusMessage(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 48.dp),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}
