package com.hamgar.soundvibe.feature.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hamgar.soundvibe.core.designsystem.component.LocalMiniPlayerInset
import com.hamgar.soundvibe.core.designsystem.component.SectionHeader
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.domain.model.OnlineSearchRow
import com.hamgar.soundvibe.domain.model.SongArtwork
import com.hamgar.soundvibe.feature.home.component.ArtistPortraitRow
import com.hamgar.soundvibe.feature.home.component.CratesRow
import com.hamgar.soundvibe.feature.home.component.FriendsRow
import com.hamgar.soundvibe.feature.home.component.HomeHeadline
import com.hamgar.soundvibe.feature.home.component.ListeningNowRow
import com.hamgar.soundvibe.feature.home.component.OnlineTopSongsRow
import com.hamgar.soundvibe.feature.home.component.RecentlyPlayedArtworkRow
import com.hamgar.soundvibe.feature.home.component.TopSongsRow
import com.hamgar.soundvibe.feature.home.component.VisualizerPanel
import kotlinx.coroutines.flow.collect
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
    onOpenSettings: () -> Unit,
    onOpenOnlineSearch: () -> Unit,
    /** One artist row — charted or the listener's own — opens their YouTube Music page. */
    onOpenArtist: (OnlineSearchRow.Artist) -> Unit,
    modifier: Modifier = Modifier, // Modifier lets me customize the appearance, layout, and behavior of a composable, similar to how CSS styles HTML elements.
    // No signed-in user to show yet; the avatar is present so the layout is final.
    viewModel: HomeViewModel = koinViewModel(), // koinViewModel is used for dependency injection
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle() //collectAsStateWithLifecycle() listens to those updates and automatically recomposes the UI when the state changes.

    // The listener's own artists resolve to a channel by name-search before opening, so they
    // arrive here as a row rather than a tap; the charted ones already are one.
    LaunchedEffect(viewModel) {
        viewModel.openArtist.collect { onOpenArtist(it) }
    }

    LazyColumn(
        modifier = modifier,
        // Was 8dp under the header that used to sit here; now it is the top of the page. The
        // bottom carries room for the floating transport, which is drawn over this list rather
        // than above it — see LocalMiniPlayerInset.
        contentPadding = PaddingValues(
            top = 18.dp,
            bottom = 24.dp + LocalMiniPlayerInset.current,
        ),
    ) {
        // Shown always, unlike everything below it: the slogan is an invitation, so it holds
        // the top of the page hardest on the one visit where nothing has been played yet.
        item {
            Box(modifier = Modifier.fillMaxWidth().padding(horizontal = PageMargin)) {
                HomeHeadline(modifier = Modifier.padding(end = 48.dp))
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.align(Alignment.TopEnd),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Settings,
                        contentDescription = "Settings",
                        tint = SoundvibeColors.TextPrimary,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }

        if (uiState.recentlyPlayed.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Recently played",
                    actionLabel = "All songs",
                    onActionClick = onOpenSongs,
                    modifier = Modifier
                        .padding(horizontal = PageMargin)
                        .padding(top = 10.dp, bottom = 6.dp),
                )
            }
        }
        if (uiState.recentlyPlayed.isNotEmpty()) {
            item {
                RecentlyPlayedArtworkRow(
                    songs = uiState.recentlyPlayed,
                    onSongClick = viewModel::onSongClick,
                )
            }
        }

        if (uiState.visibleCrates.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Crates",
                    actionLabel = "All playlists",
                    onActionClick = onOpenPlaylists,
                    modifier = Modifier
                        .padding(horizontal = PageMargin)
                        .padding(top = 8.dp, bottom = 14.dp),
                )
            }
            item {
                CratesRow(
                    crates = uiState.visibleCrates,
                    artwork = uiState.crateArtwork,
                    onCrateClick = { onOpenCrate(it.id) },
                )
            }
        }

        item {
            // The richer row when there is someone to name, the plain door otherwise. Friends
            // must always be reachable from Home: gating the only entrance on presence — which
            // no server reports yet — hid the whole screen.
            if (uiState.listeningNow.isNotEmpty()) {
                ListeningNowRow(
                    friends = uiState.listeningNow,
                    onClick = onOpenFriends,
                )
            } else {
                FriendsRow(onClick = onOpenFriends)
            }
        }
        item {
            TopSongsRow(
                onClick = onOpenTopSongs,
                // Inherits the friends row's bottom rule — there is always one above it now.
                showTopRule = false,
            )
        }

        item {
            SectionHeader(
                title = if (uiState.onlineSongsStatus == OnlineSongsStatus.CHARTS) {
                    "Top songs on YouTube Music"
                } else {
                    "YouTube Music"
                },
                actionLabel = "Browse",
                onActionClick = onOpenOnlineSearch,
                modifier = Modifier.padding(horizontal = PageMargin)
                    .padding(top = 18.dp, bottom = 12.dp),
            )
        }
        item {
            when (uiState.onlineSongsStatus) {
                OnlineSongsStatus.CHARTS, OnlineSongsStatus.SEARCH -> OnlineTopSongsRow(
                    songs = uiState.globalSongs,
                    onSongClick = viewModel::onGlobalSongClick,
                    showRank = uiState.onlineSongsStatus == OnlineSongsStatus.CHARTS,
                )
                OnlineSongsStatus.LOADING -> CircularProgressIndicator(
                    modifier = Modifier.padding(horizontal = PageMargin, vertical = 12.dp),
                )
                OnlineSongsStatus.UNAVAILABLE -> {
                    Text(
                        text = "Online music couldn't load right now.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SoundvibeColors.TextSecondary,
                        modifier = Modifier.padding(horizontal = PageMargin),
                    )
                    TextButton(
                        onClick = viewModel::refreshGlobalSongs,
                        modifier = Modifier.padding(horizontal = PageMargin),
                    ) { Text("Retry") }
                }
            }
        }

        // Under the headline rather than behind it, and full-bleed while the headline holds
        // the page margin — the meter is its own band of the page, not a texture on the type.
        item {
            VisualizerPanel(isActive = uiState.nowSpinning.isPlaying)
        }

        // One artist shelf closes the page under the meter, and which one depends on the
        // listener: a fresh install has no plays to mirror, so it opens the world's charts;
        // once there are plays, their own top artists take the slot instead.
        if (uiState.topArtists.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Your top artists",
                    modifier = Modifier
                        .padding(horizontal = PageMargin)
                        .padding(top = 18.dp, bottom = 10.dp),
                )
            }
            item {
                ArtistPortraitRow(
                    artists = uiState.topArtists,
                    key = { it.name },
                    name = { it.name },
                    artwork = { it.artwork },
                    caption = { "${it.playCount} plays" },
                    onClick = { viewModel.onArtistClick(it) },
                    modifier = Modifier.padding(horizontal = PageMargin),
                )
            }
        } else if (uiState.globalArtists.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Global artists",
                    modifier = Modifier
                        .padding(horizontal = PageMargin)
                        .padding(top = 18.dp, bottom = 10.dp),
                )
            }
            item {
                ArtistPortraitRow(
                    artists = uiState.globalArtists,
                    key = { it.browseId },
                    name = { it.title },
                    artwork = { it.thumbUrl?.let { url -> SongArtwork(songUri = url) } },
                    caption = { it.subtitle },
                    onClick = onOpenArtist,
                    modifier = Modifier.padding(horizontal = PageMargin),
                )
            }
        }

    }
}
