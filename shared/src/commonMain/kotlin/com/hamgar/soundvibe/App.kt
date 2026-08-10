package com.hamgar.soundvibe

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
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
import com.hamgar.soundvibe.core.designsystem.theme.GlowAnchor
import com.hamgar.soundvibe.core.designsystem.theme.ambientGlow
import com.hamgar.soundvibe.core.navigation.Route
import com.hamgar.soundvibe.domain.usecase.settings.ObserveSettingsUseCase
import org.koin.compose.koinInject
import com.hamgar.soundvibe.feature.friends.FriendsScreen
import com.hamgar.soundvibe.feature.home.HomeScreen
import com.hamgar.soundvibe.feature.lyricseditor.LyricsEditorScreen
import com.hamgar.soundvibe.feature.nowplaying.NowPlayingScreen
import com.hamgar.soundvibe.feature.player.PlayerViewModel
import com.hamgar.soundvibe.feature.playlists.PlaylistsScreen
import com.hamgar.soundvibe.feature.playlists.detail.PlaylistDetailScreen
import com.hamgar.soundvibe.feature.settings.SettingsScreen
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
    // Resolved outside SoundvibeTheme because it is what configures the theme. Injected as a
    // use case rather than through SettingsViewModel: the root only needs to read the
    // preferences, not the stats and storage figures that view model also loads.
    val observeSettings: ObserveSettingsUseCase = koinInject()
    val settings by observeSettings().collectAsStateWithLifecycle()

    SoundvibeTheme(
        accent = settings.accent,
        themeMode = settings.themeMode,
        displayFont = settings.displayFont,
    ) {
        var route by remember { mutableStateOf<Route>(Route.Home) }
        // Constructed for its side effect: loading the device library once per process, so no
        // screen depends on Songs having been visited first. See AppViewModel.
        koinViewModel<AppViewModel>()
        val playerViewModel: PlayerViewModel = koinViewModel()
        val playbackState by playerViewModel.playbackState.collectAsStateWithLifecycle()

        // The same wash everywhere, applied here rather than per screen so it stays put while
        // content scrolls over it. Now Playing hangs it off the bottom edge, under the deck;
        // every other screen off the top, behind the header.
        val glowAnchor = if (route == Route.NowPlaying) GlowAnchor.BOTTOM else GlowAnchor.TOP

        Box(
            modifier = Modifier
                .fillMaxSize()
                .ambientGlow(settings.glow, glowAnchor, settings.glowStyle),
        ) {
            Scaffold(
                containerColor = Color.Transparent,
                // `safeDrawing` rather than the Scaffold default, which is the system bars
                // alone. It adds the display cutout — a camera notch sits inside the status
                // bar in portrait, but in landscape it is down one side where the system-bar
                // insets are zero — and the IME, so a keyboard cannot cover the content.
                //
                // Only the *content* is inset. The glow is painted on the Box outside this
                // Scaffold and still runs edge to edge, behind the bars, which is the point of
                // drawing it at the root.
                contentWindowInsets = WindowInsets.safeDrawing,
                topBar = {
                    // Screens that draw their own header get no app bar: Home has its nav row
                    // and headline inside the scrolling content, and Songs uses ScreenHeader.
                    // The rest still fall back to this bar until they get their own design.
                    if (!route.hasOwnHeader) {
                        TopAppBar(
                            title = { Text(titleFor(route)) },
                            navigationIcon = {
                                IconButton(onClick = { route = Route.Home }) { Text("‹") }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = Color.Transparent,
                            ),
                            // Defaults to the status bar only; widened for the same
                            // landscape-cutout reason as contentWindowInsets.
                            windowInsets = WindowInsets.safeDrawing
                                .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top),
                        )
                    }
                },
                bottomBar = {
                    // Not on the full player, and not in the lyrics editor: that screen owns
                    // the transport itself, and a second title-and-play-button bar under its
                    // own controls was one play button too many.
                    if (route != Route.NowPlaying && route != Route.LyricsEditor) {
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
                // Captured into a local so the one route carrying an argument can be smart
                // cast — `route` is a delegated property, which is never smart castable.
                when (val current = route) {
                    Route.Home -> HomeScreen(
                        onOpenSongs = { route = Route.Songs },
                        onOpenPlaylists = { route = Route.Playlists },
                        onOpenTopSongs = { route = Route.TopSongs },
                        onOpenNowPlaying = { route = Route.NowPlaying },
                        onOpenFriends = { route = Route.Friends },
                        onOpenSettings = { route = Route.Settings },
                        modifier = contentModifier,
                    )
                    Route.Songs -> SongsScreen(
                        currentSongId = playbackState.currentSong?.id,
                        isPlaying = playbackState.isPlaying,
                        onBack = { route = Route.Home },
                        modifier = contentModifier,
                    )
                    Route.Playlists -> PlaylistsScreen(
                        onPlaylistClick = { route = Route.PlaylistDetail(it.id) },
                        modifier = contentModifier,
                    )
                    is Route.PlaylistDetail -> PlaylistDetailScreen(
                        playlistId = current.playlistId,
                        onBack = { route = Route.Playlists },
                        modifier = contentModifier,
                    )
                    Route.TopSongs -> TopSongsScreen(
                        onBack = { route = Route.Home },
                        modifier = contentModifier,
                    )
                    Route.Friends -> FriendsScreen(modifier = contentModifier)
                    // Padding handed over separately so its sheets can reach the physical
                    // bottom edge instead of stopping at the navigation bar.
                    Route.NowPlaying -> NowPlayingScreen(
                        onCollapse = { route = Route.Home },
                        onOpenLyricsEditor = { route = Route.LyricsEditor },
                        contentPadding = contentPadding,
                        modifier = Modifier.fillMaxSize(),
                    )
                    // Same shape as Settings: full-bleed background, content inside the safe
                    // area, so its own gradient reaches the screen edges.
                    Route.LyricsEditor -> LyricsEditorScreen(
                        onClose = { route = Route.NowPlaying },
                        glowLevel = settings.glow,
                        modifier = Modifier.fillMaxSize().padding(contentPadding),
                    )
                    // Given the raw size and the padding separately: its background is
                    // full-bleed while its content stays inside the safe area.
                    Route.Settings -> SettingsScreen(
                        onBack = { route = Route.Home },
                        onOpenSongs = { route = Route.Songs },
                        contentPadding = contentPadding,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }
}

/** Screens that render their own [com.hamgar.soundvibe.core.designsystem.component.ScreenHeader]
 *  (or equivalent) and must not get a second bar stacked above it.
 *
 *  A `when` rather than a set, so that a route carrying arguments is matched on its type —
 *  `Route.PlaylistDetail("42") in setOf(...)` can only ever be false. */
private val Route.hasOwnHeader: Boolean
    get() = when (this) {
        Route.Home, Route.Songs, Route.TopSongs, Route.NowPlaying, Route.Settings,
        Route.LyricsEditor,
        -> true
        is Route.PlaylistDetail -> true
        Route.Playlists, Route.Friends -> false
    }

private fun titleFor(route: Route): String = when (route) {
    Route.Home -> "Soundvibe"
    Route.Songs -> "Songs"
    Route.Playlists -> "Playlists"
    // Never shown — the screen draws its own header. Present to keep this exhaustive.
    is Route.PlaylistDetail -> "Playlist"
    Route.TopSongs -> "Top songs"
    Route.Friends -> "Friends"
    Route.NowPlaying -> "Now Playing"
    Route.Settings -> "Settings"
    Route.LyricsEditor -> "Edit lyrics"
}
