package com.hamgar.soundvibe.feature.home

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
    // Not wired to anything yet: there is no theme state to flip (the light design exists only
    // as a mockup) and no signed-in user to show. Present so the layout is final.
    onToggleTheme: () -> Unit = {},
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
                onToggleTheme = onToggleTheme,
                onOpenProfile = onOpenProfile,
                modifier = Modifier.padding(horizontal = PageMargin),
            )
        }

        item {
            Text(
                text = "Put something\non the platter",
                style = MaterialTheme.typography.displaySmall,
                color = SoundvibeColors.TextPrimary,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = PageMargin)
                    .padding(top = 24.dp, bottom = 28.dp),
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
            item { Spacer(modifier = Modifier.height(14.dp)) }
        }

        item {
            TopSongsCard(
                onClick = onOpenTopSongs,
                modifier = Modifier.padding(horizontal = PageMargin),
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
                        .padding(top = 36.dp, bottom = 18.dp),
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
                        .padding(top = 36.dp, bottom = 18.dp),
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

        item {
            SectionHeader(
                title = "Recently played",
                actionLabel = "All songs",
                onActionClick = onOpenSongs,
                modifier = Modifier
                    .padding(horizontal = PageMargin)
                    .padding(top = 36.dp, bottom = 8.dp),
            )
        }
        items(uiState.recentlyPlayed, key = Song::id) { song ->
            SongRow(
                song = song,
                isPlaying = song.id == uiState.nowSpinning.currentSong?.id && uiState.nowSpinning.isPlaying,
                onClick = { viewModel.onSongClick(song) },
                modifier = Modifier.padding(horizontal = PageMargin - 16.dp),
            )
        }
    }
}
