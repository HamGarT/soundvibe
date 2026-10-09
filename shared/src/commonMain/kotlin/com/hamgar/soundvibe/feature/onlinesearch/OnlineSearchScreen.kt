package com.hamgar.soundvibe.feature.onlinesearch

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hamgar.soundvibe.core.designsystem.component.LocalMiniPlayerInset
import com.hamgar.soundvibe.core.designsystem.component.OnlineResultRow
import com.hamgar.soundvibe.core.designsystem.component.ScreenHeader
import com.hamgar.soundvibe.core.designsystem.component.SearchField
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.domain.model.OnlineSearchRow
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.feature.onlinemusic.AddToPlaylistSheet
import org.koin.compose.viewmodel.koinViewModel

/** Page margin, matching the design's 22px gutter. */
private val PageMargin = 22.dp

/**
 * Internet search: a field, and — before anything is typed — a discovery page of recent
 * searches, recent plays and a wall of genres and moods.
 *
 * Structure mirrors Songs — pinned header, pinned field, chip row, content below — because
 * the two screens answer the same kind of question in the same kind of way. What differs:
 * this screen's chips pick which *kinds* of row to keep (one response arrives with songs,
 * videos, albums and artists mixed together) rather than how to sort one kind, there is no
 * selection mode, no rescan, and there are states for "asking" and "could not ask" which a
 * local filter has no need for. The empty state is not a sentence but [OnlineDiscoveryContent]
 * — the page a blank search should be.
 *
 * A tap does one of two things, and the split is the screen's only real decision. A track
 * plays from here — it is already a [Song] and the list is already a queue. A collection or
 * artist opens a page, because its songs are not on screen to play: those raw rows go out
 * through [onOpenAlbum] and [onOpenArtist] rather than being resolved in place, so the fetch,
 * the empty answer and the failure live on the page that is *about* them and the results here
 * are never traded for a spinner. Either way the tap is what remembers the query in recent
 * searches — see [OnlineSearchViewModel.onResultOpened].
 *
 * The whole page takes the IME inset (the root Scaffold deliberately does not): this screen
 * exists to be typed into, so its content shrinking above the keyboard is the point rather
 * than an exception.
 */
@Composable
fun OnlineSearchScreen(
    onBack: () -> Unit,
    onOpenAlbum: (OnlineSearchRow.Collection) -> Unit,
    onOpenArtist: (OnlineSearchRow.Artist) -> Unit,
    onOpenCategory: (String) -> Unit,
    currentSongId: String?,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    viewModel: OnlineSearchViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var pendingSong by remember { mutableStateOf<Song?>(null) }
    // Which track's ⋮ menu is open. Row icons become menus, and AddToPlaylistSheet lives on
    // under them: choosing "Add to a playlist" hands its song from this sheet to that one.
    var actionSheetSong by remember { mutableStateOf<Song?>(null) }

    // Chips only mean something when there are answers to sift — while the field is empty
    // or the ask itself failed, "All" with nothing under it is a row that says nothing.
    val showChips = uiState.hasSearched && uiState.hasAnyResults &&
        !uiState.isSearching && !uiState.hasError

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().imePadding()) {
            ScreenHeader(title = "Online search", onBack = onBack)

            // Pinned under the header for the same reason the Songs field is: results scrolling
            // their own query out of sight is a field you have to hunt for to change.
            SearchField(
                query = uiState.query,
                onQueryChange = viewModel::onQueryChange,
                placeholder = "Search YouTube Music",
                modifier = Modifier.padding(horizontal = PageMargin).padding(top = 12.dp),
            )

            if (showChips) {
                SearchFilterChips(
                    selected = uiState.filter,
                    onSelected = viewModel::onFilterChange,
                    modifier = Modifier.padding(horizontal = PageMargin).padding(top = 12.dp),
                )
            }

            when {
                uiState.isSearching -> CenteredMessage { CircularProgressIndicator() }

                uiState.hasError -> CenteredMessage {
                    Text(
                        text = "Couldn't reach YouTube Music. Check your connection and try again.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SoundvibeColors.TextSecondary,
                        textAlign = TextAlign.Center,
                    )
                }

                uiState.showDiscovery -> OnlineDiscoveryContent(
                    recentSearches = uiState.recentSearches,
                    recentlyPlayed = uiState.recentlyPlayed,
                    currentSongId = currentSongId,
                    isPlaying = isPlaying,
                    onRecentSearch = viewModel::onRecentSearch,
                    onClearRecentSearches = viewModel::onClearRecentSearches,
                    onSongClick = viewModel::onRecentlyPlayedClick,
                    onOpenCategory = onOpenCategory,
                )

                uiState.rows.isEmpty() -> CenteredMessage {
                    Text(
                        // Two empties, two sentences — see OnlineSearchUiState: a filter that
                        // excluded everything, and a query nothing matched.
                        text = if (uiState.hasAnyResults) {
                            "No ${uiState.filter.label.lowercase()} match \u201C${uiState.query.trim()}\u201D."
                        } else {
                            "Nothing matches \u201C${uiState.query.trim()}\u201D."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = SoundvibeColors.TextSecondary,
                        textAlign = TextAlign.Center,
                    )
                }

                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        top = 16.dp,
                        // Room for the floating transport drawn over this list.
                        bottom = 24.dp + LocalMiniPlayerInset.current,
                    ),
                ) {
                    items(uiState.rows, key = OnlineSearchRow::id) { row ->
                        Column(modifier = Modifier.padding(horizontal = PageMargin)) {
                            OnlineResultRow(
                                row = row,
                                isCurrent = (row as? OnlineSearchRow.Track)?.song?.id == currentSongId &&
                                    isPlaying,
                                onClick = {
                                    viewModel.onResultOpened()
                                    when (row) {
                                        is OnlineSearchRow.Track -> viewModel.onRowClick(row)
                                        is OnlineSearchRow.Collection -> onOpenAlbum(row)
                                        is OnlineSearchRow.Artist -> onOpenArtist(row)
                                    }
                                },
                                onShowActions = (row as? OnlineSearchRow.Track)?.let { track ->
                                    { actionSheetSong = track.song }
                                },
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
            }
        }

        // "Add to a playlist" and the ⋮ sheet it opened from. The playlist picker is a
        // separate layer so it can decouple from the moment the user taps: the action sheet
        // dismisses, and its row hands the chosen song to the picker below it.
        AddToPlaylistSheet(
            song = pendingSong,
            onDismiss = { pendingSong = null },
        )

        SongActionsSheet(
            song = actionSheetSong,
            onDismiss = { actionSheetSong = null },
            onPlayNext = { actionSheetSong?.let(viewModel::onPlayNext) },
            onAddToQueue = { actionSheetSong?.let(viewModel::onAddToQueue) },
            onAddToPlaylist = {
                val song = actionSheetSong
                actionSheetSong = null
                pendingSong = song
            },
        )
    }
}

/** Centers one line of content in the space where the list would be. */
@Composable
private fun CenteredMessage(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 48.dp),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}
