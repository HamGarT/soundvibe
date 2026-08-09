package com.hamgar.soundvibe.feature.home

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hamgar.soundvibe.core.designsystem.component.SectionHeader
import com.hamgar.soundvibe.core.designsystem.component.SongRow
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.feature.home.component.CratesRow
import com.hamgar.soundvibe.feature.home.component.HomeTopBar
import com.hamgar.soundvibe.feature.home.component.ListeningNowRow
import com.hamgar.soundvibe.feature.home.component.NowSpinningCard
import com.hamgar.soundvibe.feature.home.component.TopSongsCard
import org.koin.compose.viewmodel.koinViewModel

/** The page margin. The two horizontally scrolling rows opt out of it and apply it as their
 *  own `contentPadding` instead, so their content can scroll out past the screen edge rather
 *  than stopping short of it. */
private val PageMargin = 24.dp

@Composable
fun HomeScreen(
    onOpenSongs: () -> Unit,
    onOpenPlaylists: () -> Unit,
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

        uiState.nowSpinning.currentSong?.let { song ->
            item {
                NowSpinningCard(
                    title = song.title,
                    artist = song.artist,
                    isPlaying = uiState.nowSpinning.isPlaying,
                    onClick = onOpenNowPlaying,
                    modifier = Modifier.padding(horizontal = PageMargin),
                )
            }

        }

        item {
            TopSongsCard(
                onClick = onOpenTopSongs,
                modifier = Modifier.padding(horizontal = PageMargin).padding(top = 12.dp),
            )
        }

        if (uiState.listeningNow.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Listening now",
                    actionLabel = "All friends",
                    onActionClick = onOpenFriends,
                    modifier = Modifier
                        .padding(horizontal = PageMargin)
                        .padding(top = 30.dp, bottom = 14.dp),
                )
            }
            item {
                ListeningNowRow(
                    friends = uiState.listeningNow,
                    onFriendClick = { onOpenFriends() },
                    contentPadding = PaddingValues(horizontal = PageMargin),
                )
            }
        }

        if (uiState.crates.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Crates",
                    actionLabel = "All playlists",
                    onActionClick = onOpenPlaylists,
                    modifier = Modifier
                        .padding(horizontal = PageMargin)
                        .padding(top = 30.dp, bottom = 14.dp),
                )
            }
            item {
                CratesRow(
                    crates = uiState.crates,
                    onCrateClick = { onOpenPlaylists() },
                    contentPadding = PaddingValues(horizontal = PageMargin),
                )
            }
        }

        // Hidden until something has actually been played, like the two sections above —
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
