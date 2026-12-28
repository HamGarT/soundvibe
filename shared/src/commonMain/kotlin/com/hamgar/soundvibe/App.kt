package com.hamgar.soundvibe

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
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
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.ImageLoader
import coil3.compose.setSingletonImageLoaderFactory
import kotlinx.coroutines.flow.collect
import com.hamgar.soundvibe.core.designsystem.component.BottomNavBar
import com.hamgar.soundvibe.core.designsystem.component.LocalMiniPlayerInset
import com.hamgar.soundvibe.core.designsystem.component.MiniPlayerBar
import com.hamgar.soundvibe.core.designsystem.component.NavDestination
import com.hamgar.soundvibe.core.designsystem.image.withPlatformArtwork
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeTheme
import com.hamgar.soundvibe.core.designsystem.theme.GlowAnchor
import com.hamgar.soundvibe.core.designsystem.theme.AmbientGlow
import com.hamgar.soundvibe.core.designsystem.theme.LocalGlowBackdrop
import com.hamgar.soundvibe.core.designsystem.theme.LocalSoundvibeColors
import com.hamgar.soundvibe.core.navigation.PendingDeepLink
import com.hamgar.soundvibe.core.navigation.Route
import com.hamgar.soundvibe.domain.model.FilmGrainScope
import com.hamgar.soundvibe.domain.model.artwork
import com.hamgar.soundvibe.domain.usecase.playback.ObservePlaybackNoticesUseCase
import com.hamgar.soundvibe.domain.usecase.settings.ObserveSettingsUseCase
import org.koin.compose.koinInject
import com.hamgar.soundvibe.feature.albums.detail.AlbumDetailScreen
import com.hamgar.soundvibe.feature.auth.AuthGate
import com.hamgar.soundvibe.feature.auth.AuthReason
import com.hamgar.soundvibe.feature.discovery.DiscoveryCategoryScreen
import com.hamgar.soundvibe.feature.friends.FriendsScreen
import com.hamgar.soundvibe.feature.friends.ListeningTogetherScreen
import com.hamgar.soundvibe.feature.friends.sent.SentRequestsScreen
import com.hamgar.soundvibe.feature.home.HomeScreen
import com.hamgar.soundvibe.feature.home.BubbleDiscoveryScreen
import com.hamgar.soundvibe.feature.insight.DailyInsightScreen
import com.hamgar.soundvibe.feature.lyricseditor.LyricsEditorScreen
import com.hamgar.soundvibe.feature.nowplaying.NowPlayingScreen
import com.hamgar.soundvibe.feature.onlinemusic.OnlineArtistShelfScreen
import com.hamgar.soundvibe.feature.onlinemusic.OnlineArtistShelfSource
import com.hamgar.soundvibe.feature.onlinemusic.OnlineSource
import com.hamgar.soundvibe.feature.onlinemusic.OnlineTracksScreen
import com.hamgar.soundvibe.feature.onlinesearch.OnlineSearchScreen
import com.hamgar.soundvibe.feature.player.PlayerViewModel
import com.hamgar.soundvibe.feature.playlists.PlaylistsScreen
import com.hamgar.soundvibe.feature.playlists.detail.PlaylistDetailScreen
import com.hamgar.soundvibe.core.designsystem.component.BackgroundImage
import com.hamgar.soundvibe.core.designsystem.component.FilmGrainSettings
import com.hamgar.soundvibe.core.designsystem.component.filmGrain
import com.hamgar.soundvibe.core.designsystem.component.isBackdropBlurSupported
import com.hamgar.soundvibe.feature.settings.SettingsScreen
import com.hamgar.soundvibe.feature.settings.advanced.AdvancedAppearanceScreen
import com.hamgar.soundvibe.feature.songs.SongsScreen
import com.hamgar.soundvibe.feature.topsongs.TopSongsScreen
import com.hamgar.soundvibe.feature.topsongs.ListeningRecapScreen
import com.hamgar.soundvibe.feature.topsongs.TopSongsPosterScreen
import org.koin.compose.viewmodel.koinViewModel

/**
 * Compose root: theme + a hand-rolled back stack (see [Route]). Swap for Compose Multiplatform
 * Navigation if deep links or saved state across process death are ever needed — still not worth
 * the dependency for a list of routes and three operations on it.
 *
 * The ambient glow is painted once here, behind a transparent [Scaffold], so it stays fixed
 * while each screen's content scrolls under it.
 */
@Suppress("DEPRECATION")
@OptIn(ExperimentalMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
fun App() {
    // Teaches Coil to resolve SongArtwork, which is how cover art reaches every screen. Set on
    // the singleton loader here, at the one root both platforms come through, so no screen has
    // to carry a loader of its own.
    setSingletonImageLoaderFactory { context ->
        ImageLoader.Builder(context).withPlatformArtwork().build()
    }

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
        pageColorHex = settings.backgroundColorHex,
        filmGrain = FilmGrainSettings(settings.filmGrain, settings.filmGrainStrength),
    ) {
        // The whole trail, not just where we are: the system back button needs somewhere to go,
        // and a crate reachable from two places needs to return to whichever one opened it.
        // Never empty — Home is the floor, and popping stops there.
        val appViewModel: AppViewModel = koinViewModel()
        val backStack = remember { mutableStateListOf<Route>(Route.Home) }
        val route = backStack.last()

        // The wash recedes while its page is scrolled; the state lives with the theme and is
        // driven from here. Hung on the root below, where the connection catches the deltas of
        // every scrollable inside it, so no screen has to know the glow exists.
        //
        // Reset on navigation because a page restored to its old scroll position dispatches no
        // delta to say it moved, so the wash would otherwise be left faded on a fresh page.
        val glowBackdrop = LocalGlowBackdrop.current
        LaunchedEffect(route) { glowBackdrop.reset() }

        // Lives for the whole composition, outliving any one screen: this is what lets a page
        // hand its scroll position to SaveableStateProvider and get it back after a pop.
        // Deliberately keyed per route — see the when below — rather than held, so every page
        // keeps its own place and pages with ids never collide.
        val saveableStateHolder = rememberSaveableStateHolder()

        fun push(destination: Route) {
            // Tapping the way you already came in should not stack a second copy to back out of.
            if (backStack.last() != destination) backStack.add(destination)
        }

        fun pop() {
            if (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
        }

        // A tab is a sideways move, not a push: the trail is reset to Home plus the tab, so back
        // from any tab lands on Home and back from Home leaves the app. Stacking tabs instead
        // would make back retrace every tap of the bar, which is not what the bar is for.
        fun selectTab(destination: Route) {
            backStack.clear()
            backStack.add(Route.Home)
            if (destination != Route.Home) backStack.add(destination)
        }

        // Disabled on Home with nothing behind it, which hands the press back to the platform —
        // that is the one place where back is supposed to close the app.
        BackHandler(enabled = backStack.size > 1) { pop() }

        // A tap on a "your friend is playing" notification lands here. It arrives as an
        // Intent on the platform side, which has no way to reach this back stack directly —
        // see PendingDeepLink. Collected rather than read once, because the tap can happen
        // while the app is already open and the composition long since created.
        val pendingDeepLink: PendingDeepLink = koinInject()
        val deepLink by pendingDeepLink.route.collectAsStateWithLifecycle()
        LaunchedEffect(deepLink) {
            // Consumed, not just read: a rotation re-runs this effect, and a destination left
            // in the slot would drag the user back out of wherever they had navigated to.
            pendingDeepLink.consume()?.let {
                appViewModel.dismissBubbleDiscovery()
                selectTab(it)
            }
        }

        // Screens report when they put up a modal, because the mini player would otherwise
        // draw over it: the bar is an overlay on top of the content, so it outranks anything
        // a screen raises from inside its own slot. See PlaylistDetailScreen.
        var modalOpen by remember { mutableStateOf(false) }
        // The one thing app start cannot wait for: a device opened before first unlock keeps
        // its Keystore closed until then, so the startup restore fails with nothing wrong. Redo
        // it whenever the app returns to the foreground — AppViewModel decides whether the
        // failure was actually retryable, so this stays a cheap no-op for everyone else.
        LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { appViewModel.onForeground() }
        val playerViewModel: PlayerViewModel = koinViewModel()
        val playbackState by playerViewModel.playbackState.collectAsStateWithLifecycle()

        // Failures worth hearing about no matter which screen is up — a track that could not
        // be played, say — are announced from the root as a snackbar rather than wherever the
        // failure happened, so the message draws over the whole app and never gets scrolled
        // away with a list.
        val snackbarHostState = remember { SnackbarHostState() }
        val observePlaybackNotices: ObservePlaybackNoticesUseCase = koinInject()
        LaunchedEffect(Unit) {
            observePlaybackNotices().collect { snackbarHostState.showSnackbar(it) }
        }

        // The same wash everywhere, applied here rather than per screen so it stays put while
        // content scrolls over it. Now Playing hangs it off the bottom edge, under the deck;
        // every other screen off the top, behind the header.
        val glowAnchor = if (route == Route.NowPlaying) GlowAnchor.BOTTOM else GlowAnchor.TOP

        val backgroundImage = settings.backgroundImagePath

        Box(
            modifier = Modifier
                .fillMaxSize()
                // Feeds the ambient wash its scroll position: the connection on the theme's
                // backdrop state receives the deltas of every scrollable drawn below and grades
                // the wash to black once a page leaves its top. See GlowBackdropState.
                .nestedScroll(glowBackdrop.connection)
                // The EVERYWHERE answer: one texture over the whole picture — screens,
                // sheets, the transport, type and all. Ahead of the glow in the chain, which
                // is what puts it *above* it: a draw modifier wraps everything after it and
                // paints once that has been drawn.
                //
                // BACKDROP is the other side of exactly this line, and is drawn below as a
                // layer of its own instead.
                .filmGrain(
                    enabled = settings.filmGrain == FilmGrainScope.EVERYWHERE,
                    strength = settings.filmGrainStrength,
                )
                // One or the other, never both — see BackgroundImage. The page fill and the
                // wash are painted as one modifier only while there is no photograph; with one
                // in place both are dropped, since the image already covers the page and a wash
                // over a photograph reads as a stain.
                .then(
                    if (backgroundImage == null) {
                        Modifier.background(LocalSoundvibeColors.current.page)
                    } else {
                        Modifier
                    },
                ),
        ) {
            // The wash is its own layer, above the page fill and below every screen, so its
            // blur softens the colour without touching the app drawn over it. Dropped entirely
            // when a photograph is set. See AmbientGlow.
            if (backgroundImage == null) {
                // Only Home fades the wash away as it scrolls: its content reads against plain
                // black as it moves, but on every other screen a receding wash just looked odd,
                // so the light holds steady there.
                AmbientGlow(
                    level = settings.glow,
                    anchor = glowAnchor,
                    style = settings.glowStyle,
                    reactsToScroll = route == Route.Home,
                )
            }

            if (backgroundImage != null) {
                BackgroundImage(
                    path = backgroundImage,
                    scrimPercent = settings.backgroundScrim,
                    // Resolved here rather than inside the component: a device that cannot
                    // blur should not be paying for a layer that produces the same pixels
                    // it was already showing. See isBackdropBlurSupported.
                    frostedStrength = if (settings.frostedGlass && isBackdropBlurSupported) {
                        settings.frostedGlassStrength
                    } else {
                        0
                    },
                )
            }

            // The BACKDROP answer: a layer of its own, above the page fill and above a
            // background photograph, below everything else in the app.
            //
            // A sibling rather than a modifier on the Box, because the photograph is a child:
            // painted through the Box's own modifier chain the texture would end up under the
            // image and invisible whenever one is set. Here it lands on whatever the
            // background turned out to be, and every screen is then drawn over it — which is
            // the whole point of this option. No pointer input: it is an empty Box with
            // nothing but a texture in it.
            if (settings.filmGrain == FilmGrainScope.BACKDROP) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .filmGrain(enabled = true, strength = settings.filmGrainStrength),
                )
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
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    // The nav bar alone. The mini player is *not* here: a bar in this slot has
                    // the layout reserve a strip for it, and content stopping above the strip
                    // means nothing ever passes behind the glass. It is drawn over the content
                    // instead — see barShowing below.
                    if (route != Route.NowPlaying && route != Route.LyricsEditor && route != Route.ListeningTogether && !modalOpen) {
                        Column {
                            // Only on the top-level destinations. On a pushed page — a crate,
                            // advanced appearance — the way out is that page's own back
                            // affordance, and a nav bar offering four sideways jumps would
                            // bury it.
                            route.navDestination?.let { current ->
                                BottomNavBar(
                                    current = current,
                                    onSelect = { destination ->
                                        selectTab(
                                            when (destination) {
                                                NavDestination.HOME -> Route.Home
                                                NavDestination.PLAYLISTS -> Route.Playlists
                                                NavDestination.SEARCH -> Route.OnlineSearch
                                                NavDestination.FRIENDS -> Route.Friends
                                            },
                                        )
                                    },
                                )
                            }
                        }
                    }
                },
            ) { contentPadding ->
                val layoutDirection = LocalLayoutDirection.current
                val bottomInset = contentPadding.calculateBottomPadding()

// Tabs whose content passes behind the floating bar
                val floatsOverContent = route == Route.Home ||
                        route == Route.Playlists ||
                        route == Route.OnlineSearch

                val ownsTopInset = route == Route.Playlists || route == Route.PlaylistShelf || route == Route.Downloads

                val contentModifier = Modifier.fillMaxSize().padding(
                    start = contentPadding.calculateStartPadding(layoutDirection),
                    top = if (ownsTopInset) 0.dp else contentPadding.calculateTopPadding(),
                    end = contentPadding.calculateEndPadding(layoutDirection),
                    bottom = if (floatsOverContent) 0.dp else bottomInset,
                )

                // Not on the full player, and not in the lyrics editor: that screen owns the
                // transport itself, and a second title-and-play-button bar under its own
                // controls was one play button too many.
                val song = playbackState.currentSong
                val barShowing = song != null &&
                    route != Route.NowPlaying && route != Route.LyricsEditor &&
                    route != Route.ListeningTogether && !modalOpen

                // Measured rather than assumed. The bar's height follows its text, which
                // follows the user's font scale, and a hardcoded figure would leave the last
                // row of every list either covered or floating above a gap.
                var barHeight by remember { mutableStateOf(0.dp) }
                val density = LocalDensity.current

                Box(modifier = Modifier.fillMaxSize()) {
                    val miniPlayerHeight = if (barShowing) barHeight else 0.dp
                    CompositionLocalProvider(
                        LocalMiniPlayerInset provides
                                miniPlayerHeight + if (floatsOverContent) bottomInset else 0.dp,
                    ) {
                        // Preserved per route instead of per position in the stack, so a page's
                        // scroll (and a search's scroll, and its open sheets) survives leaving it
                        // and coming back — an album visited twice keeps the same spot in the
                        // list the first visit ended at. Keyed on the route's string so two
                        // albums, or the same album from two paths, never share a slot.
                        saveableStateHolder.SaveableStateProvider(route.toString()) {
                        // Captured into a local so the one route carrying an argument can be smart
                        // cast — `route` is a delegated property, which is never smart castable.
                        when (val current = route) {
                            Route.Home -> HomeScreen(
                                onOpenSongs = { push(Route.Downloads) },
                                onOpenPlaylists = { push(Route.Playlists) },
                                onOpenCrate = { push(Route.PlaylistDetail(it)) },
                                onOpenTopSongs = { push(Route.ListeningRecap) },
                                onOpenNowPlaying = { push(Route.NowPlaying) },
                                onOpenFriends = { push(Route.Friends) },
                                onOpenSettings = { push(Route.Settings) },
                                onOpenOnlineSearch = { selectTab(Route.OnlineSearch) },
                                // A charted artist opens the same internet artist page a
                                // search result does — one destination for both.
                                onOpenArtist = { row ->
                                    push(
                                        Route.OnlineArtist(
                                            browseId = row.browseId,
                                            title = row.title,
                                            subtitle = row.subtitle,
                                            thumbUrl = row.thumbUrl,
                                        ),
                                    )
                                },
                                modifier = contentModifier,
                            )
                            Route.Downloads -> SongsScreen(
                                currentSongId = playbackState.currentSong?.id,
                                isPlaying = playbackState.isPlaying,
                                // Reached through Library now — the local library is a page you
                                // browse, not a tab of its own, so its way out is its own back.
                                onBack = { pop() },
                                modifier = contentModifier,
                            )
                            // A tab now, reached from the bar dead centre: the whole internet
                            // behind the middle slot. The deep-link path still lands here via
                            // selectTab, which is the same stack shape as a tap.
                            Route.OnlineSearch -> OnlineSearchScreen(
                                onBack = { pop() },
                                onOpenAlbum = { row ->
                                    // The row already carried the header — name, byline, cover —
                                    // so only its collection id goes to the next page and the
                                    // header is whole the instant the page appears.
                                    push(
                                        Route.OnlineAlbum(
                                            playlistId = row.playlistId,
                                            title = row.title,
                                            subtitle = row.subtitle,
                                            thumbUrl = row.thumbUrl,
                                        ),
                                    )
                                },
                                onOpenArtist = { row ->
                                    push(
                                        Route.OnlineArtist(
                                            browseId = row.browseId,
                                            title = row.title,
                                            subtitle = row.subtitle,
                                            thumbUrl = row.thumbUrl,
                                        ),
                                    )
                                },
                                // A genre or mood tile opens a page built from a curated search
                                // phrase — see DiscoveryCatalog — not from local metadata the
                                // library does not carry.
                                onOpenCategory = { push(Route.DiscoveryCategory(it)) },
                                currentSongId = playbackState.currentSong?.id,
                                isPlaying = playbackState.isPlaying,
                                modifier = contentModifier,
                            )
                            Route.Playlists, Route.PlaylistShelf -> PlaylistsScreen(
                                onPlaylistClick = { push(Route.PlaylistDetail(it.id)) },
                                onAlbumClick = { push(Route.AlbumDetail(it.id)) },
                                onOpenLikedSongs = { push(Route.PlaylistDetail(com.hamgar.soundvibe.domain.model.LIKED_SONGS_ID)) },
                                onOpenPlaylistShelf = { push(Route.PlaylistShelf) },
                                onBackFromPlaylistShelf = if (current == Route.PlaylistShelf) ::pop else null,
                                // The local songs shelf lives here now, as one of the options
                                // of the user's own library — see PlaylistsScreen.
                                onOpenSongs = { push(Route.Downloads) },
                                onOpenDownloads = { push(Route.Downloads) },
                                modifier = contentModifier,
                            )
                            // Padding handed over separately, as the crate page below: the list
                            // is inset for the mini player while the page itself is not.
                            is Route.AlbumDetail -> AlbumDetailScreen(
                                albumId = current.albumId,
                                onBack = { pop() },
                                contentPadding = contentPadding,
                                modifier = Modifier.fillMaxSize(),
                            )
                            // Padding handed over separately, like Settings: its menu sheet has to
                            // reach the physical bottom edge rather than stopping at the mini player.
                            is Route.PlaylistDetail -> PlaylistDetailScreen(
                                playlistId = current.playlistId,
                                onBack = { pop() },
                                contentPadding = contentPadding,
                                onModalVisibleChange = { modalOpen = it },
                                modifier = Modifier.fillMaxSize(),
                            )
                            // A discovery tile's page: a hero for the category and a shelf per
                            // kind of result its search returned. Song taps play, collection and
                            // artist taps return here through the same two pages the search
                            // screen opens.
                            is Route.DiscoveryCategory -> DiscoveryCategoryScreen(
                                categoryId = current.categoryId,
                                onBack = { pop() },
                                onOpenAlbum = { row ->
                                    push(
                                        Route.OnlineAlbum(
                                            playlistId = row.playlistId,
                                            title = row.title,
                                            subtitle = row.subtitle,
                                            thumbUrl = row.thumbUrl,
                                        ),
                                    )
                                },
                                onOpenArtist = { row ->
                                    push(
                                        Route.OnlineArtist(
                                            browseId = row.browseId,
                                            title = row.title,
                                            subtitle = row.subtitle,
                                            thumbUrl = row.thumbUrl,
                                        ),
                                    )
                                },
                                modifier = Modifier.fillMaxSize().padding(contentPadding),
                            )
                            // The internet pages are one screen fed by whichever entry point opened them: the album
                            // case plays the collection's own tracks, the artist case the composer's
                            // leading songs, and the artist-songs case the "Show all" playlist that
                            // leading list points at. What they render is identical — see
                            // OnlineTracksScreen. Header data is the tapped row's own.
                            is Route.OnlineAlbum -> OnlineTracksScreen(
                                source = OnlineSource.Album(current.playlistId),
                                title = current.title,
                                subtitle = current.subtitle,
                                thumbUrl = current.thumbUrl,
                                onBack = { pop() },
                                contentPadding = contentPadding,
                                modifier = Modifier.fillMaxSize(),
                            )
                            is Route.OnlineArtist -> OnlineTracksScreen(
                                source = OnlineSource.Artist(current.browseId),
                                title = current.title,
                                subtitle = current.subtitle,
                                thumbUrl = current.thumbUrl,
                                onBack = { pop() },
                                onOpenAllSongs = { allPlaylistId ->
                                    // The top-songs shelf's "Show all" is the channel's own
                                    // auto-playlist — the full song list behind the preview —
                                    // and it plays through the same page an album does, with
                                    // the artist's own header.
                                    push(
                                        Route.OnlineArtistSongs(
                                            playlistId = allPlaylistId,
                                            title = current.title,
                                            subtitle = current.subtitle,
                                            thumbUrl = current.thumbUrl,
                                        ),
                                    )
                                },
                                onOpenRelease = { row ->
                                    // An album or single card on a shelf opens the same page a
                                    // search result's collection does.
                                    push(
                                        Route.OnlineAlbum(
                                            playlistId = row.playlistId,
                                            title = row.title,
                                            subtitle = row.subtitle,
                                            thumbUrl = row.thumbUrl,
                                        ),
                                    )
                                },
                                onOpenRelatedArtist = { row ->
                                    push(
                                        Route.OnlineArtist(
                                            browseId = row.browseId,
                                            title = row.title,
                                            subtitle = row.subtitle,
                                            thumbUrl = row.thumbUrl,
                                        ),
                                    )
                                },
                                onOpenSeeAll = { door, _ ->
                                    push(
                                        Route.OnlineArtistShelf(
                                            browseId = door.browseId,
                                            params = door.params,
                                            title = door.title,
                                        ),
                                    )
                                },
                                contentPadding = contentPadding,
                                modifier = Modifier.fillMaxSize(),

                            )
                            is Route.OnlineArtistSongs -> OnlineTracksScreen(
                                source = OnlineSource.Album(
                                    playlistId = current.playlistId,
                                    // The list is the channel's own, so its header shows one
                                    // of its tracks once loaded — see the flag's contract.
                                    randomTrackCover = true,
                                ),
                                title = current.title,
                                subtitle = current.subtitle,
                                thumbUrl = current.thumbUrl,
                                onBack = { pop() },
                                contentPadding = contentPadding,
                                modifier = Modifier.fillMaxSize(),
                                fullBleedHeader = true,
                            )
                            // A shelf's "See all": the albums or singles list behind a preview,
                            // a grid of the same cards the shelf drew. A card opens its page as
                            // it does from the shelf.
                            is Route.OnlineArtistShelf -> OnlineArtistShelfScreen(
                                source = OnlineArtistShelfSource(
                                    browseId = current.browseId,
                                    params = current.params,
                                ),
                                title = current.title,
                                onBack = { pop() },
                                onOpenRelease = { row ->
                                    push(
                                        Route.OnlineAlbum(
                                            playlistId = row.playlistId,
                                            title = row.title,
                                            subtitle = row.subtitle,
                                            thumbUrl = row.thumbUrl,
                                        ),
                                    )
                                },
                                modifier = Modifier.fillMaxSize().padding(contentPadding),
                            )
                            Route.TopSongs -> TopSongsScreen(
                                onBack = { pop() },
                                modifier = contentModifier,
                            )
                            Route.ListeningRecap -> ListeningRecapScreen(
                                onBack = { pop() },
                                onOpenTopSongs = { push(Route.TopSongsPoster) },
                                modifier = contentModifier,
                            )
                            Route.TopSongsPoster -> TopSongsPosterScreen(
                                onBack = { pop() },
                                onOpenFullRanking = { push(Route.TopSongs) },
                                modifier = contentModifier,
                            )
                            // The one destination behind an account. Dismissing backs out rather than
                            // leaving the user on an empty Friends screen they cannot use.
                            Route.Friends -> AuthGate(
                                reason = AuthReason.SeeFriends,
                                onDismiss = { pop() },
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                FriendsScreen(
                                    onBack = { pop() },
                                    onOpenSession = { push(Route.ListeningTogether) },
                                    onOpenNowPlaying = { push(Route.NowPlaying) },
                                    onSentRequests = { push(Route.SentRequests) },
                                    contentPadding = contentPadding,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                            Route.ListeningTogether -> AuthGate(
                                reason = AuthReason.SeeFriends,
                                onDismiss = { pop() },
                                modifier = Modifier.fillMaxSize().padding(contentPadding),
                            ) {
                                ListeningTogetherScreen(
                                    onBack = { pop() },
                                    contentPadding = contentPadding,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                            // Gated too: it is only reachable from Friends, but a session can
                            // expire while it is open, and an ungated page would then be a
                            // screen full of somebody else's pending requests.
                            Route.SentRequests -> AuthGate(
                                reason = AuthReason.SeeFriends,
                                onDismiss = { pop() },
                                modifier = Modifier.fillMaxSize().padding(contentPadding),
                            ) {
                                SentRequestsScreen(
                                    onBack = { pop() },
                                    contentPadding = contentPadding,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                            // Padding handed over separately so its sheets can reach the physical
                            // bottom edge instead of stopping at the navigation bar.
                            Route.NowPlaying -> NowPlayingScreen(
                                onCollapse = { pop() },
                                onOpenLyricsEditor = { push(Route.LyricsEditor) },
                                contentPadding = contentPadding,
                                modifier = Modifier.fillMaxSize(),
                            )
                            // Same shape as Settings: full-bleed background, content inside the safe
                            // area, so its own gradient reaches the screen edges.
                            Route.LyricsEditor -> LyricsEditorScreen(
                                onClose = { pop() },
                                glowLevel = settings.glow,
                                backgroundImagePath = backgroundImage,
                                modifier = Modifier.fillMaxSize().padding(contentPadding),
                            )
                            // Given the raw size and the padding separately: its background is
                            // full-bleed while its content stays inside the safe area.
                            Route.Settings -> SettingsScreen(
                                // Opened from Home's header, with a way back to the same page.
                                onBack = { pop() },
                                onOpenSongs = { push(Route.Downloads) },
                                onOpenAdvancedAppearance = { push(Route.AdvancedAppearance) },
                                onOpenDailyInsight = { push(Route.DailyInsight) },
                                contentPadding = contentPadding,
                                modifier = Modifier.fillMaxSize(),
                            )
                            // Same full-bleed shape as Settings, and given the glow settings for the
                            // same reason: it paints its own background over the app-root wash.
                            Route.AdvancedAppearance -> AdvancedAppearanceScreen(
                                onBack = { pop() },
                                glowLevel = settings.glow,
                                glowStyle = settings.glowStyle,
                                contentPadding = contentPadding,
                                modifier = Modifier.fillMaxSize(),
                            )
                            // Drawn as a full-screen overlay below, outside the Scaffold.
                            Route.DailyInsight -> Unit
                        }
                        }
                    }

                // Over the content, not beside it. Placed clear of whatever the Scaffold has
                // at the bottom — the nav bar on a tab, the gesture pill on a pushed page —
                // which is what `contentPadding` measures.
                if (barShowing && song != null) {
                    MiniPlayerBar(
                        title = song.title,
                        artist = song.artist,
                        isPlaying = playbackState.isPlaying,
                        onTogglePlayPause = playerViewModel::onTogglePlayPause,
                        artwork = song.artwork,
                        onClick = { push(Route.NowPlaying) },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = contentPadding.calculateBottomPadding())
                            // Inside that padding, so what is reported is the bar itself
                            // rather than the bar plus the gap it is held above.
                            .onSizeChanged { barHeight = with(density) { it.height.toDp() } },
                    )
                }
                }
            }

            when {
                route == Route.DailyInsight -> DailyInsightScreen(
                    onClose = { pop() },
                    initialLibraryScanComplete = appViewModel.initialLibraryScanComplete,
                )
                appViewModel.showLaunchInsight -> DailyInsightScreen(
                    onClose = appViewModel::dismissBubbleDiscovery,
                    initialLibraryScanComplete = appViewModel.initialLibraryScanComplete,
                )
                appViewModel.showBubbleDiscovery -> BubbleDiscoveryScreen(
                    onContinue = appViewModel::dismissBubbleDiscovery,
                    initialLibraryScanComplete = appViewModel.initialLibraryScanComplete,
                )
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
 * A pushed page returns null on purpose: a crate is reached *from* Library, and lighting that
 * tab up while offering three sideways jumps would compete with the back arrow that is the
 * real way out.
 */
private val Route.navDestination: NavDestination?
    get() = when (this) {
        Route.Home -> NavDestination.HOME
        Route.Playlists -> NavDestination.PLAYLISTS
        Route.OnlineSearch -> NavDestination.SEARCH
        Route.Friends -> NavDestination.FRIENDS
        else -> null
    }

private fun titleFor(route: Route): String = when (route) {
    Route.Home -> "Soundvibe"
    Route.Downloads -> "Downloads"
    Route.Playlists -> "Library"
    Route.PlaylistShelf -> "Playlists"
    // Never shown — the screen draws its own header. Present to keep this exhaustive.
    is Route.PlaylistDetail -> "Playlist"
    is Route.AlbumDetail -> "Album"
    is Route.OnlineAlbum -> "Album"
    is Route.OnlineArtist -> "Artist"
    is Route.OnlineArtistSongs -> "Artist"
    is Route.OnlineArtistShelf -> route.title
    Route.TopSongs -> "Top songs"
    Route.TopSongsPoster -> "My top songs"
    Route.ListeningRecap -> "Your music"
    Route.Friends -> "My tag"
    Route.ListeningTogether -> "Listening together"
    Route.SentRequests -> "Sent requests"
    Route.NowPlaying -> "Now Playing"
    Route.Settings -> "Settings"
    Route.LyricsEditor -> "Edit lyrics"
    Route.AdvancedAppearance -> "Advanced"
    Route.DailyInsight -> "Daily insight"
    // Never shown �?" the screen draws its own header. Present to keep this exhaustive.
    Route.OnlineSearch -> "Online search"
    is Route.DiscoveryCategory -> "Browse"
}
