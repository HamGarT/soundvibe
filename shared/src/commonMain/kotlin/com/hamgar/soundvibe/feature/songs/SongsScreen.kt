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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hamgar.soundvibe.core.common.formatStorageSize
import com.hamgar.soundvibe.core.designsystem.component.LocalMiniPlayerInset
import com.hamgar.soundvibe.core.designsystem.component.RefreshBox
import com.hamgar.soundvibe.core.designsystem.component.ScreenHeader
import com.hamgar.soundvibe.core.designsystem.component.SearchField
import com.hamgar.soundvibe.core.designsystem.component.SearchGlyph
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.core.designsystem.component.TrashGlyph
import com.hamgar.soundvibe.feature.songs.component.DeleteRed
import com.hamgar.soundvibe.feature.songs.component.FormatFilterChips
import com.hamgar.soundvibe.feature.songs.component.OnDeleteRed
import com.hamgar.soundvibe.feature.songs.component.RescanButton
import com.hamgar.soundvibe.feature.songs.component.SelectionBar
import com.hamgar.soundvibe.feature.songs.component.SongListRow
import org.koin.compose.viewmodel.koinViewModel

/** Page margin, matching the design's 22px gutter. */
private val PageMargin = 22.dp

@Composable
fun SongsScreen(
    currentSongId: String?,
    isPlaying: Boolean,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    viewModel: SongsViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Column(modifier = modifier.fillMaxSize()) {
        if (!uiState.isSelecting) {
            Row(
                modifier = Modifier.fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, top = 40.dp, bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = "DOWNLOADS",
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = 46.sp,
                        fontWeight = FontWeight.Black,
                    ),
                    color = SoundvibeColors.TextPrimary,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                )
                SearchGlyph(
                    color = SoundvibeColors.TextPrimary,
                    modifier = Modifier.clickable {
                        if (uiState.isSearchOpen) viewModel.onSearchClose() else viewModel.onSearchOpen()
                    },
                )
                Text(
                    text = "←",
                    fontSize = 34.sp,
                    color = SoundvibeColors.TextPrimary,
                    modifier = Modifier.clickable { onBack?.invoke() },
                )
            }
        } else ScreenHeader(
            title = "Select tracks",
            onBack = viewModel::onClearSelection,
            trailing = {
                HeaderDeleteAction(
                    count = uiState.selectedCount,
                    isDeleting = uiState.isDeleting,
                    onClick = viewModel::onDeleteSelectedClick,
                )
            },
        )

        // Pinned under the header rather than placed in the list: a search field that scrolls
        // away while its own results are being read is a field you have to hunt for to change.
        if (uiState.isSearchOpen) {
            SearchField(
                query = uiState.searchQuery,
                onQueryChange = viewModel::onSearchQueryChanged,
                placeholder = "Title, artist or album",
                modifier = Modifier.padding(horizontal = PageMargin).padding(top = 12.dp),
            )
        }

        // Pull down to rescan the device — the same operation the button at the foot of the
        // list performs. Both stay: the gesture is the fast way once you know it is there, and
        // the dashed button is the one that tells you the library can be rescanned at all.
        //
        // Off during a selection, where a pull that reshuffled the list under a half-built
        // selection would be a way to lose work by accident.
        RefreshBox(
            isRefreshing = uiState.isRescanning,
            onRefresh = viewModel::onRescanClick,
            enabled = !uiState.isSelecting,
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    top = 16.dp,
                    // Room for the floating transport drawn over this list.
                    bottom = 24.dp + LocalMiniPlayerInset.current,
                ),
            ) {
                item {
                    FormatFilterChips(
                        selected = uiState.formatFilter,
                        onSelected = viewModel::onFormatFilterSelected,
                        contentPadding = PaddingValues(horizontal = PageMargin),
                    )
                }

                item {
                    val rowModifier = Modifier
                        .padding(horizontal = PageMargin)
                        .padding(top = 20.dp, bottom = 2.dp)

                    if (uiState.isSelecting) {
                        SelectionBar(
                            selectedCount = uiState.selectedCount,
                            selectedSizeBytes = uiState.selectedSizeBytes,
                            allSelected = uiState.allVisibleSelected,
                            onClearSelection = viewModel::onClearSelection,
                            onSelectAllToggled = viewModel::onSelectAllToggled,
                            modifier = rowModifier,
                        )
                    } else {
                        SummaryRow(
                            songCount = uiState.songs.size,
                            storageUsedBytes = uiState.storageUsedBytes,
                            sortOrder = uiState.sortOrder,
                            onSortToggled = viewModel::onSortToggled,
                            modifier = rowModifier,
                        )
                    }
                }

                when {
                    uiState.isLoading -> item { StatusMessage { CircularProgressIndicator() } }

                    uiState.permissionDenied -> item {
                        StatusMessage {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                Text(
                                    // Once the OS stops prompting, "tap to grant" would be a
                                    // dead end: the request returns a denial and no dialog
                                    // ever appears. The copy points at Settings instead, and the
                                    // action below is the only one that can actually help.
                                    text = if (uiState.permissionPermanentlyDenied) {
                                        "Soundvibe needs access to your audio files. Turn it on " +
                                            "in Settings to build your library."
                                    } else {
                                        "Soundvibe needs access to your audio files to build your library."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = SoundvibeColors.TextSecondary,
                                    textAlign = TextAlign.Center,
                                )
                                if (uiState.permissionPermanentlyDenied) {
                                    Text(
                                        text = "OPEN SETTINGS",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SoundvibeColors.Accent,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable(onClick = viewModel::onOpenSettingsClick)
                                            .padding(horizontal = 18.dp, vertical = 10.dp),
                                    )
                                }
                            }
                        }
                    }

                    uiState.songs.isEmpty() -> item {
                        StatusMessage {
                            Text(
                                // A library with nothing in it and a search that found nothing are
                                // different problems, and telling someone mid-search that they
                                // have no audio files reads as the app having lost everything.
                                text = if (uiState.isSearchEmpty) {
                                    "Nothing matches \"${uiState.searchQuery.trim()}\"."
                                } else {
                                    "No audio files found on this device yet."
                                },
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
                                isSelected = song.id in uiState.selectedIds,
                                selectionActive = uiState.isSelecting,
                                onLongClick = { viewModel.onSongToggled(song) },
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

    if (uiState.showDeleteConfirmation) {
        DeleteConfirmation(
            count = uiState.selectedCount,
            sizeBytes = uiState.selectedSizeBytes,
            onConfirm = viewModel::onDeleteSelectedConfirmed,
            onDismiss = viewModel::onDeleteDismissed,
        )
    }
}

/**
 * The delete action in the header while a selection is open.
 *
 * Carries the count as well as the icon. It sits opposite a back arrow that now *clears* the
 * selection rather than leaving the screen, and the number is what makes the difference between
 * those two obvious — one says how many tracks it is about to destroy, the other says nothing.
 */
@Composable
private fun HeaderDeleteAction(
    count: Int,
    isDeleting: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (isDeleting) DeleteRed.copy(alpha = 0.35f) else DeleteRed)
            .clickable(enabled = !isDeleting, onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TrashGlyph(size = 15.dp, color = OnDeleteRed)
        Text(
            text = "$count",
            style = MaterialTheme.typography.labelSmall,
            color = OnDeleteRed,
        )
    }
}

/**
 * Confirms a bulk delete before anything leaves the device.
 *
 * Present even though Android 11+ raises its own system consent dialog straight afterwards.
 * The two are not redundant: below API 30 the delete is direct and this is the *only* thing
 * standing in front of it, and on iOS the files are in the app's own sandbox with no system
 * step at all. A destructive, irreversible action reached by a single tap needs a stop
 * somewhere, and only this one is on every platform.
 *
 * It names the count and the size rather than the tracks. The list is right behind the dialog
 * with every selected row tinted, so repeating it here would just push the buttons off screen
 * on a long selection.
 */
@Composable
private fun DeleteConfirmation(
    count: Int,
    sizeBytes: Long,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (count == 1) "Delete this track?" else "Delete $count tracks?",
                style = MaterialTheme.typography.titleLarge,
                color = SoundvibeColors.TextPrimary,
            )
        },
        text = {
            Text(
                text = "This removes ${formatStorageSize(sizeBytes)} from your device " +
                    "permanently. It cannot be undone.",
                style = MaterialTheme.typography.bodyMedium,
                color = SoundvibeColors.TextSecondary,
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    text = "Delete",
                    style = MaterialTheme.typography.titleSmall,
                    color = DeleteRed,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = "Cancel",
                    style = MaterialTheme.typography.titleSmall,
                    color = SoundvibeColors.TextSecondary,
                )
            }
        },
        containerColor = SoundvibeColors.SurfaceElevated,
    )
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

