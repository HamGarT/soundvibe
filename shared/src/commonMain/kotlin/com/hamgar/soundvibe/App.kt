package com.hamgar.soundvibe

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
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
import com.hamgar.soundvibe.core.designsystem.component.BottomNavBar
import com.hamgar.soundvibe.core.designsystem.component.MiniPlayerBar
import com.hamgar.soundvibe.core.designsystem.component.NavDestination
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeTheme
import com.hamgar.soundvibe.core.designsystem.theme.GlowAnchor
import com.hamgar.soundvibe.core.designsystem.theme.ambientGlow
import com.hamgar.soundvibe.core.navigation.Route
import com.hamgar.soundvibe.domain.usecase.settings.ObserveSettingsUseCase
import org.koin.compose.koinInject
import com.hamgar.soundvibe.feature.auth.AuthGate
import com.hamgar.soundvibe.feature.auth.AuthReason
import com.hamgar.soundvibe.feature.friends.FriendsScreen
import com.hamgar.soundvibe.feature.home.HomeScreen
import com.hamgar.soundvibe.feature.lyricseditor.LyricsEditorScreen
import com.hamgar.soundvibe.feature.nowplaying.NowPlayingScreen
import com.hamgar.soundvibe.feature.player.PlayerViewModel
import com.hamgar.soundvibe.feature.playlists.PlaylistsScreen
import com.hamgar.soundvibe.feature.playlists.detail.PlaylistDetailScreen
import com.hamgar.soundvibe.core.designsystem.component.BackgroundImage
import com.hamgar.soundvibe.feature.settings.SettingsScreen
import com.hamgar.soundvibe.feature.settings.advanced.AdvancedAppearanceScreen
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
        customAccentHex = settings.customAccentHex,
        themeMode = settings.themeMode,
        displayFont = settings.displayFont,
    ) {
        var route by remember { mutableStateOf<Route>(Route.Home) }

        // A crate is now reachable from two places, and the back stack is one level deep, so
        // the way out has to be recorded on the way in. The alternative is a real back stack —
        // see [Route], which already notes when that becomes worth the dependency.
        var crateOrigin by remember { mutableStateOf<Route>(Route.Playlists) }

        // Screens report when they put up a modal, because the mini player would otherwise
        // draw over it — the Scaffold places its bottomBar after the content slot, and a
        // screen only ever gets the content slot. See PlaylistDetailScreen.
        var modalOpen by remember { mutableStateOf(false) }
        // Constructed for its side effect: loading the device library once per process, so no
        // screen depends on Songs having been visited first. See AppViewModel.
        koinViewModel<AppViewModel>()
        val playerViewModel: PlayerViewModel = koinViewModel()
        val playbackState by playerViewModel.playbackState.collectAsStateWithLifecycle()

        // The same wash everywhere, applied here rather than per screen so it stays put while
        // content scrolls over it. Now Playing hangs it off the bottom edge, under the deck;
        // every other screen off the top, behind the header.
        val glowAnchor = if (route == Route.NowPlaying) GlowAnchor.BOTTOM else GlowAnchor.TOP

        val backgroundImage = settings.backgroundImagePath

        Box(
            modifier = Modifier
                .fillMaxSize()
                // One or the other, never both — see BackgroundImage. With a photograph in
                // place the page fill would also be hidden behind it, so the modifier is
                // dropped entirely rather than being handed GlowLevel.OFF, which still paints
                // the ink underneath.
                .then(
                    if (backgroundImage == null) {
                        Modifier.ambientGlow(settings.glow, glowAnchor, settings.glowStyle)
                    } else {
                        Modifier
                    },
                ),
        ) {
            if (backgroundImage != null) {
                BackgroundImage(path = backgroundImage, scrimPercent = settings.backgroundScrim)
            }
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
                // The system bars and the cutout, but **not** the IME.
                //
                // `safeDrawing` includes the keyboard, which meant every screen shrank
                // whenever one appeared anywhere in the app. On a scrolling screen that only
                // shortens the viewport, but Now Playing is a fixed column with a weighted
                // middle pane, so the deck concertinaed while a text field in an unrelated
                // sheet had focus.
                //
                // The cutout is still here for the reason it always was: a camera notch sits
                // inside the status bar in portrait, but in landscape it is down one side
                // where the system-bar insets are zero.
                //
                // Screens that edit text in their own body now take the IME themselves — see
                // LyricsEditorScreen. The sheets already did.
                contentWindowInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout),
                bottomBar = {
                    // Not on the full player, and not in the lyrics editor: that screen owns
                    // the transport itself, and a second title-and-play-button bar under its
                    // own controls was one play button too many.
                    if (route != Route.NowPlaying && route != Route.LyricsEditor && !modalOpen) {
                        Column {
                            // Above the nav bar, not below it. The player is about what is
                            // sounding now and the bar is about where you are; stacked the
                            // other way the transport would sit under the destination you
                            // just tapped, which reads as belonging to it.
                            playbackState.currentSong?.let { song ->
                                MiniPlayerBar(
                                    title = song.title,
                                    artist = song.artist,
                                    isPlaying = playbackState.isPlaying,
                                    onTogglePlayPause = playerViewModel::onTogglePlayPause,
                                    artworkUri = song.albumArtUri,
                                    onClick = { route = Route.NowPlaying },
                                    insetBottom = route.navDestination == null,
                                )
                            }

                            // Only on the top-level destinations. On a pushed page — a crate,
                            // advanced appearance — the way out is that page's own back
                            // affordance, and a nav bar offering four sideways jumps would
                            // bury it.
                            route.navDestination?.let { current ->
                                BottomNavBar(
                                    current = current,
                                    onSelect = { destination ->
                                        route = when (destination) {
                                            NavDestination.HOME -> Route.Home
                                            NavDestination.SONGS -> Route.Songs
                                            NavDestination.PLAYLISTS -> Route.Playlists
                                            NavDestination.FRIENDS -> Route.Friends
                                            NavDestination.SETTINGS -> Route.Settings
                                        }
                                    },
                                )
                            }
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
                        onOpenCrate = {
                            crateOrigin = Route.Home
                            route = Route.PlaylistDetail(it)
                        },
                        onOpenTopSongs = { route = Route.TopSongs },
                        onOpenNowPlaying = { route = Route.NowPlaying },
                        onOpenFriends = { route = Route.Friends },
                        modifier = contentModifier,
                    )
                    Route.Songs -> SongsScreen(
                        currentSongId = playbackState.currentSong?.id,
                        isPlaying = playbackState.isPlaying,
                        // A tab, not a page pushed over Home: the way elsewhere is the bar.
                        onBack = null,
                        modifier = contentModifier,
                    )
                    Route.Playlists -> PlaylistsScreen(
                        onPlaylistClick = {
                            crateOrigin = Route.Playlists
                            route = Route.PlaylistDetail(it.id)
                        },
                        modifier = contentModifier,
                    )
                    // Padding handed over separately, like Settings: its menu sheet has to
                    // reach the physical bottom edge rather than stopping at the mini player.
                    is Route.PlaylistDetail -> PlaylistDetailScreen(
                        playlistId = current.playlistId,
                        onBack = { route = crateOrigin },
                        contentPadding = contentPadding,
                        onModalVisibleChange = { modalOpen = it },
                        modifier = Modifier.fillMaxSize(),
                    )
                    Route.TopSongs -> TopSongsScreen(
                        onBack = { route = Route.Home },
                        modifier = contentModifier,
                    )
                    // The one destination behind an account. Dismissing goes Home rather than
                    // leaving the user on an empty Friends screen they cannot use.
                    Route.Friends -> AuthGate(
                        reason = AuthReason.SeeFriends,
                        onDismiss = { route = Route.Home },
                        modifier = Modifier.fillMaxSize().padding(contentPadding),
                    ) {
                        FriendsScreen(
                            onBack = { route = Route.Home },
                            contentPadding = contentPadding,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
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
                        backgroundImagePath = backgroundImage,
                        modifier = Modifier.fillMaxSize().padding(contentPadding),
                    )
                    // Given the raw size and the padding separately: its background is
                    // full-bleed while its content stays inside the safe area.
                    Route.Settings -> SettingsScreen(
                        // A tab now, reached from the bar rather than pushed over Home.
                        onBack = null,
                        onOpenSongs = { route = Route.Songs },
                        onOpenAdvancedAppearance = { route = Route.AdvancedAppearance },
                        contentPadding = contentPadding,
                        modifier = Modifier.fillMaxSize(),
                    )
                    // Same full-bleed shape as Settings, and given the glow settings for the
                    // same reason: it paints its own background over the app-root wash.
                    Route.AdvancedAppearance -> AdvancedAppearanceScreen(
                        onBack = { route = Route.Settings },
                        glowLevel = settings.glow,
                        glowStyle = settings.glowStyle,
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
/**
 * Which tab of the bottom bar a route belongs to, or null for pages that are not one.
 *
 * A pushed page returns null on purpose: a crate is reached *from* Crates, and lighting that
 * tab up while offering three sideways jumps would compete with the back arrow that is the
 * real way out.
 */
private val Route.navDestination: NavDestination?
    get() = when (this) {
        Route.Home -> NavDestination.HOME
        Route.Songs -> NavDestination.SONGS
        Route.Playlists -> NavDestination.PLAYLISTS
        Route.Friends -> NavDestination.FRIENDS
        Route.Settings -> NavDestination.SETTINGS
        else -> null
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
    Route.AdvancedAppearance -> "Advanced"
}
