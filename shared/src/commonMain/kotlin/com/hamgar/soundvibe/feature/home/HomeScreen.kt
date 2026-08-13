package com.hamgar.soundvibe.feature.home

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hamgar.soundvibe.core.designsystem.component.SectionHeader
import com.hamgar.soundvibe.core.designsystem.component.SongRow
import com.hamgar.soundvibe.feature.home.component.ContinueListening
import com.hamgar.soundvibe.feature.home.component.CratesGrid
import com.hamgar.soundvibe.feature.home.component.HomeTopBar
import com.hamgar.soundvibe.feature.home.component.FriendsRow
import com.hamgar.soundvibe.feature.home.component.ListeningNowRow
import com.hamgar.soundvibe.feature.home.component.NowSpinningDeck
import com.hamgar.soundvibe.feature.home.component.TopSongsRow
import org.koin.compose.viewmodel.koinViewModel

/**
 * The page margin.
 *
 * Applied per item rather than as the list's `contentPadding`, because the middle of the page
 * is deliberately full-bleed: the deck, the two summary rows and the crate grid all run to the
 * screen edges, and only the headline, the section markers and the track rows hold this
 * margin. A list-level padding would inset everything and there would be no way back out.
 */
private val PageMargin = 16.dp

@Composable
fun HomeScreen(
    onOpenSongs: () -> Unit,
    onOpenPlaylists: () -> Unit,
    /** One crate, by id — the grid tile opens the crate it shows, not the list it came from. */
    onOpenCrate: (String) -> Unit,
    onOpenTopSongs: () -> Unit,
    onOpenNowPlaying: () -> Unit,
    onOpenFriends: () -> Unit,
    modifier: Modifier = Modifier, // Modifier lets me customize the appearance, layout, and behavior of a composable, similar to how CSS styles HTML elements.
    onOpenSettings: () -> Unit = {},
    // No signed-in user to show yet; the avatar is present so the layout is final.
    onOpenProfile: () -> Unit = {},
    viewModel: HomeViewModel = koinViewModel(), // koinViewModel is used for dependency injection
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle() //collectAsStateWithLifecycle() listens to those updates and automatically recomposes the UI when the state changes.

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp),
    ) {
        item {
            HomeTopBar(
                onOpenSongs = onOpenSongs,
                onOpenPlaylists = onOpenPlaylists,
                onOpenTopSongs = onOpenTopSongs,
                onOpenSettings = onOpenSettings,
                onOpenProfile = onOpenProfile,
                modifier = Modifier.padding(horizontal = PageMargin),
            )
        }

        // The headline and the deck are one unit: the title names the track, the deck is the
        // way back into it. Neither appears with nothing playing and nothing played — there is
        // no track to continue, and a deck with an empty platter would just be decoration.
        uiState.nowSpinning.currentSong?.let { song ->
            item {
                ContinueListening(
                    song = song,
                    modifier = Modifier
                        .padding(horizontal = 12.dp)
                        .padding(top = 18.dp),
                )
            }
            item {
                NowSpinningDeck(
                    isPlaying = uiState.nowSpinning.isPlaying,
                    onClick = onOpenNowPlaying,
                    modifier = Modifier.padding(top = 18.dp),
                    albumArtUri = song.albumArtUri,
                )
            }
        }

        // Full-bleed and rule-separated, so the two read as one pair of doors. Only the first
        // of the pair draws a top rule — see HomeSummaryRow.showTopRule.
        item {
            // The richer row when there is someone to name, the plain door otherwise. Friends
            // must always be reachable from Home: gating the only entrance on presence — which
            // no server reports yet — hid the whole screen.
            if (uiState.listeningNow.isNotEmpty()) {
                ListeningNowRow(
                    friends = uiState.listeningNow,
                    onClick = onOpenFriends,
                    showTopRule = true,
                )
            } else {
                FriendsRow(onClick = onOpenFriends, showTopRule = true)
            }
        }
        item {
            TopSongsRow(
                onClick = onOpenTopSongs,
                // Inherits the friends row's bottom rule — there is always one above it now.
                showTopRule = false,
            )
        }

        if (uiState.visibleCrates.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Crates",
                    actionLabel = "All playlists",
                    onActionClick = onOpenPlaylists,
                    modifier = Modifier
                        .padding(horizontal = PageMargin)
                        .padding(top = 26.dp, bottom = 14.dp),
                )
            }
            item {
                CratesGrid(
                    crates = uiState.visibleCrates,
                    onCrateClick = { onOpenCrate(it.id) },
                )
            }
        }

        // Hidden until something has actually been played, like the sections above —
        // "Recently played" with nothing under it reads as broken rather than as empty.
        if (uiState.recentlyPlayed.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Recently played",
                    actionLabel = "All songs",
                    onActionClick = onOpenSongs,
                    modifier = Modifier
                        .padding(horizontal = PageMargin)
                        .padding(top = 28.dp, bottom = 6.dp),
                )
            }
        }
        itemsIndexed(uiState.recentlyPlayed, key = { _, song -> song.id }) { index, song ->
            SongRow(
                song = song,
                isPlaying = song.id == uiState.nowSpinning.currentSong?.id && uiState.nowSpinning.isPlaying,
                onClick = { viewModel.onSongClick(song) },
                // The last row drops its rule so the list does not end on a line with nothing
                // under it.
                showDivider = index < uiState.recentlyPlayed.lastIndex,
                modifier = Modifier.padding(horizontal = PageMargin),
            )
        }
    }
}
