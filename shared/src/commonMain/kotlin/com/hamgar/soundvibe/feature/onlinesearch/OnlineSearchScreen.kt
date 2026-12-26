package com.hamgar.soundvibe.feature.onlinesearch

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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.MicNone
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hamgar.soundvibe.core.designsystem.component.LocalMiniPlayerInset
import com.hamgar.soundvibe.core.designsystem.component.OnlineResultRow
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.domain.model.OnlineSearchRow
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.model.LIKED_SONGS_ID
import com.hamgar.soundvibe.domain.usecase.playlist.AddSongToPlaylistUseCase
import com.hamgar.soundvibe.domain.usecase.playlist.ObservePlaylistsUseCase
import com.hamgar.soundvibe.domain.usecase.playlist.RemoveSongFromPlaylistUseCase
import com.hamgar.soundvibe.feature.onlinemusic.AddToPlaylistSheet
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

/** Page margin, matching the design's 22px gutter. */
private val PageMargin = 22.dp

/**
 * Internet search: a field, and — before anything is typed — a discovery page of recent
 * searches, recent plays and a wall of genres and moods.
 *
 * Structure mirrors Songs — pinned search bar, chip row, content below — because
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
    val playlists by koinInject<ObservePlaylistsUseCase>().invoke().collectAsStateWithLifecycle()
    val addLikedSong: AddSongToPlaylistUseCase = koinInject()
    val removeLikedSong: RemoveSongFromPlaylistUseCase = koinInject()
    val scope = rememberCoroutineScope()
    val likedIds = playlists.firstOrNull { it.id == LIKED_SONGS_ID }?.songIds.orEmpty()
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
            OnlineSearchBar(
                query = uiState.query,
                onQueryChange = viewModel::onQueryChange,
                onBack = onBack,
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
            isLiked = actionSheetSong?.id?.let { it in likedIds } == true,
            onDismiss = { actionSheetSong = null },
            onLike = {
                val song = actionSheetSong
                actionSheetSong = null
                if (song != null) scope.launch {
                    if (song.id in likedIds) removeLikedSong(LIKED_SONGS_ID, song.id)
                    else addLikedSong(LIKED_SONGS_ID, song)
                }
            },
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

/** Search and navigation share one compact header. */
@Composable
private fun OnlineSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onBack: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    val pillColor = Color(0xFF202020)

    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f).height(46.dp).clip(CircleShape).background(pillColor),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier.size(44.dp).clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "Back",
                    modifier = Modifier.size(21.dp),
                    tint = Color.White,
                )
            }
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(
                        text = "Type to search",
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color(0xFFB7B7B7),
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = Color.White),
                    cursorBrush = SolidColor(Color.White),
                    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                    modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                )
            }
            if (query.isEmpty()) {
                Icon(
                    Icons.Outlined.MicNone,
                    contentDescription = null,
                    modifier = Modifier.padding(end = 15.dp).size(22.dp),
                    tint = Color.White,
                )
            } else {
                Box(
                    modifier = Modifier.size(40.dp).clickable { onQueryChange("") },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Outlined.Close,
                        contentDescription = "Clear search",
                        modifier = Modifier.size(21.dp),
                        tint = Color.White,
                    )
                }
            }
        }
        Box(
            modifier = Modifier.size(46.dp).clip(CircleShape).background(pillColor),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Outlined.GraphicEq,
                contentDescription = null,
                modifier = Modifier.size(23.dp),
                tint = Color.White,
            )
        }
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
