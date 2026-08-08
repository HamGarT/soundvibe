package com.hamgar.soundvibe

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hamgar.soundvibe.core.designsystem.component.MiniPlayerBar
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeTheme
import com.hamgar.soundvibe.core.designsystem.theme.ambientGlow
import com.hamgar.soundvibe.core.navigation.Route
import com.hamgar.soundvibe.feature.friends.FriendsScreen
import com.hamgar.soundvibe.feature.home.HomeScreen
import com.hamgar.soundvibe.feature.nowplaying.NowPlayingScreen
import com.hamgar.soundvibe.feature.player.PlayerViewModel
import com.hamgar.soundvibe.feature.playlists.PlaylistsScreen
import com.hamgar.soundvibe.feature.songs.SongsScreen
import com.hamgar.soundvibe.feature.topsongs.TopSongsScreen
import org.koin.compose.viewmodel.koinViewModel

/**
 * Compose root: theme + a hand-rolled single-level back stack (see [Route]). Swap for
 * Compose Multiplatform Navigation if deep links or a real back stack are ever needed —
 * not worth the dependency for six flat destinations plus one sheet.
 *
 * The ambient glow is painted once here, behind a transparent [Scaffold], so it stays fixed
 * while each screen's content scrolls under it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun App() {
    SoundvibeTheme {
        var route by remember { mutableStateOf<Route>(Route.Home) }
        // Constructed for its side effect: loading the device library once per process, so no
        // screen depends on Songs having been visited first. See AppViewModel.
        koinViewModel<AppViewModel>()
        val playerViewModel: PlayerViewModel = koinViewModel()
        val playbackState by playerViewModel.playbackState.collectAsStateWithLifecycle()

        Box(modifier = Modifier.fillMaxSize().ambientGlow()) {
            Scaffold(
                containerColor = Color.Transparent,
                topBar = {
                    // Screens that draw their own header get no app bar: Home has its nav row
                    // and headline inside the scrolling content, and Songs uses ScreenHeader.
                    // The rest still fall back to this bar until they get their own design.
                    if (route !in routesWithOwnHeader) {
                        TopAppBar(
                            title = { Text(titleFor(route)) },
                            navigationIcon = {
                                IconButton(onClick = { route = Route.Home }) { Text("‹") }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = Color.Transparent,
                            ),
                        )
                    }
                },
                bottomBar = {
                    if (route != Route.NowPlaying) {
                        playbackState.currentSong?.let { song ->
                            MiniPlayerBar(
                                title = song.title,
                                artist = song.artist,
                                isPlaying = playbackState.isPlaying,
                                onTogglePlayPause = playerViewModel::onTogglePlayPause,
                                artworkUri = song.albumArtUri,
                                onClick = { route = Route.NowPlaying },
                            )
                        }
                    }
                },
            ) { contentPadding ->
                val contentModifier = Modifier.fillMaxSize().padding(contentPadding)
                when (route) {
                    Route.Home -> HomeScreen(
                        onOpenSongs = { route = Route.Songs },
                        onOpenPlaylists = { route = Route.Playlists },
                        onOpenTopSongs = { route = Route.TopSongs },
                        onOpenNowPlaying = { route = Route.NowPlaying },
                        onOpenFriends = { route = Route.Friends },
                        modifier = contentModifier,
                    )
                    Route.Songs -> SongsScreen(
                        currentSongId = playbackState.currentSong?.id,
                        isPlaying = playbackState.isPlaying,
                        onBack = { route = Route.Home },
                        modifier = contentModifier,
                    )
                    Route.Playlists -> PlaylistsScreen(onPlaylistClick = {}, modifier = contentModifier)
                    Route.TopSongs -> TopSongsScreen(
                        onBack = { route = Route.Home },
                        modifier = contentModifier,
                    )
                    Route.Friends -> FriendsScreen(modifier = contentModifier)
                    Route.NowPlaying -> NowPlayingScreen(modifier = contentModifier)
                }
            }
        }
    }
}

/** Screens that render their own [com.hamgar.soundvibe.core.designsystem.component.ScreenHeader]
 *  (or equivalent) and must not get a second bar stacked above it. */
private val routesWithOwnHeader = setOf(Route.Home, Route.Songs, Route.TopSongs)

private fun titleFor(route: Route): String = when (route) {
    Route.Home -> "Soundvibe"
    Route.Songs -> "Songs"
    Route.Playlists -> "Playlists"
    Route.TopSongs -> "Top songs"
    Route.Friends -> "Friends"
    Route.NowPlaying -> "Now Playing"
}
