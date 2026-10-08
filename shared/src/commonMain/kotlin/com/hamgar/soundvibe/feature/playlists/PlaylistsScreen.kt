package com.hamgar.soundvibe.feature.playlists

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hamgar.soundvibe.core.designsystem.component.LocalMiniPlayerInset
import com.hamgar.soundvibe.core.designsystem.component.ArrowUpRight
import com.hamgar.soundvibe.core.designsystem.component.ArtworkFill
import com.hamgar.soundvibe.core.designsystem.component.ArtworkImage
import com.hamgar.soundvibe.core.designsystem.component.NoteGlyph
import com.hamgar.soundvibe.core.designsystem.component.RefreshBox
import com.hamgar.soundvibe.core.designsystem.component.SearchField
import com.hamgar.soundvibe.core.designsystem.component.StripedArtwork
import com.hamgar.soundvibe.core.designsystem.component.diagonalStripes
import com.hamgar.soundvibe.core.designsystem.component.duotone
import com.hamgar.soundvibe.core.designsystem.component.stripeFilter
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.core.designsystem.theme.readableOn
import com.hamgar.soundvibe.domain.model.Album
import com.hamgar.soundvibe.domain.model.Playlist
import com.hamgar.soundvibe.domain.model.SongArtwork
import com.hamgar.soundvibe.domain.model.ShelfGridStyle
import com.hamgar.soundvibe.domain.model.ShelfViewMode
import com.hamgar.soundvibe.feature.playlists.component.AlbumsList
import com.hamgar.soundvibe.feature.playlists.component.AlbumsPane
import com.hamgar.soundvibe.feature.playlists.component.CratesList
import com.hamgar.soundvibe.feature.playlists.component.CratesTabs
import com.hamgar.soundvibe.feature.playlists.component.EmptyShelf
import com.hamgar.soundvibe.feature.playlists.component.LocalShelfGridStyle
import com.hamgar.soundvibe.feature.playlists.component.ShelfOptionsSheet
import com.hamgar.soundvibe.feature.playlists.component.TilePadding
import com.hamgar.soundvibe.feature.playlists.component.WideHeight
import com.hamgar.soundvibe.feature.playlists.component.gridEdges
import com.hamgar.soundvibe.feature.playlists.component.mosaicCell
import com.hamgar.soundvibe.feature.playlists.component.mosaicShelf
import com.hamgar.soundvibe.feature.playlists.component.shelfContentPadding
import org.koin.compose.viewmodel.koinViewModel

// The mosaic's geometry — unit height, spans, block size, grid rules — lives in Mosaic.kt,
// shared with the album shelf so the two panes are the same layout with different things in it.

/**
 * The Library destination: two shelves — the user's crates and the device's albums — under one
 * masthead that doubles as the switch between them. See [CratesTabs].
 *
 * The crates pane is an editorial mosaic; the albums pane is a plain two-up grid. That asymmetry
 * is the point, and is argued where each one is defined.
 *
 * One more thing lives here: the local songs screen, as a single option pinned under the
 * masthead. The bar holds Library and Search as peers now, so the whole song list — the oldest
 * shelf of the app — is an option *of* the library rather than a place of its own to stand.
 */
@Composable
fun PlaylistsScreen(
    onPlaylistClick: (Playlist) -> Unit,
    onAlbumClick: (Album) -> Unit,
    onOpenSongs: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PlaylistsViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    // A Box so the options sheet can be drawn over the whole screen rather than inside the
    // column it configures.
    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // The tab pair *is* this screen's header. There is no ScreenHeader above it: the
            // title it would carry is one of the two words already on the line, and a
            // top-level tab has no back arrow to place.
            CratesTabs(
                selected = uiState.tab,
                onSelected = viewModel::onTabSelected,
                isSearchOpen = uiState.isSearchOpen,
                onToggleSearch = viewModel::onToggleSearch,
                isOptionsOpen = uiState.isOptionsSheetVisible,
                onOpenOptions = viewModel::onOpenOptions,
            )

            // The whole local library in one row: the songs screen, now an option of the
            // library rather than a tab of its own. Pinned like the search field below it,
            // because a door you have to scroll for is a door that stops existing.
            SongsOptionRow(
                onClick = onOpenSongs,
                modifier = Modifier.padding(horizontal = 22.dp).padding(bottom = 4.dp),
            )

            // Pinned under the masthead rather than placed in the pane: a field that scrolls
            // away while its own results are being read is a field you have to hunt for to
            // change.
            if (uiState.isSearchOpen) {
                SearchField(
                    query = uiState.query,
                    onQueryChange = viewModel::onQueryChange,
                    // Names the shelf being looked at, though the term is applied to both —
                    // see PlaylistsViewModel.onQueryChange.
                    placeholder = when (uiState.tab) {
                        CratesTab.CRATES -> "Playlist name"
                        CratesTab.ALBUMS -> "Album, artist or track"
                    },
                    modifier = Modifier.padding(horizontal = 22.dp).padding(bottom = 4.dp),
                )
            }

            // Pull down to re-read the device, which is what the albums shelf is built from.
            // The gesture stays live on both tabs — see PlaylistsViewModel.onRefresh.
            RefreshBox(
                isRefreshing = uiState.isRefreshing,
                onRefresh = viewModel::onRefresh,
                modifier = Modifier.fillMaxSize().padding(top = 12.dp),
            ) {
                // Provided around the panes rather than passed into them: the style reaches
                // every tile, every empty cell and every wide row, and those are built inside
                // lambdas the mosaic calls — see LocalShelfGridStyle.
                CompositionLocalProvider(LocalShelfGridStyle provides uiState.gridStyle) {
                    // The tab picks what is on the shelf, the mode picks how it is laid out.
                    when (uiState.tab) {
                        CratesTab.CRATES -> when (uiState.viewMode) {
                            ShelfViewMode.GRID -> CratesPane(
                                crates = uiState.playlists,
                                covers = uiState.crateCovers,
                                isSearching = uiState.isSearching,
                                onClick = onPlaylistClick,
                            )
                            ShelfViewMode.LIST -> CratesList(
                                crates = uiState.playlists,
                                isSearching = uiState.isSearching,
                                onClick = onPlaylistClick,
                            )
                        }
                        CratesTab.ALBUMS -> when (uiState.viewMode) {
                            ShelfViewMode.GRID -> AlbumsPane(
                                albums = uiState.albums,
                                isSearching = uiState.isSearching,
                                onAlbumClick = onAlbumClick,
                            )
                            ShelfViewMode.LIST -> AlbumsList(
                                albums = uiState.albums,
                                isSearching = uiState.isSearching,
                                onAlbumClick = onAlbumClick,
                            )
                        }
                    }
                }
            }
        }

        ShelfOptionsSheet(
            visible = uiState.isOptionsSheetVisible,
            viewMode = uiState.viewMode,
            gridStyle = uiState.gridStyle,
            onViewModeSelected = viewModel::onViewModeSelected,
            onGridStyleSelected = viewModel::onGridStyleSelected,
            onDismiss = viewModel::onOptionsDismiss,
        )
    }
}

/**
 * The door to the local songs screen, as an option of the library.
 *
 * A quiet row rather than a tile: the panes below are about what a crate or an album *is*,
 * and this is a place to go, so it borrows the wide-row language (a surface, a mark, a label,
 * an arrow) instead of asking to be read as cover art.
 */
@Composable
private fun SongsOptionRow(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(SoundvibeColors.Surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NoteGlyph(size = 24.dp, color = SoundvibeColors.TextSecondary)
        Text(
            text = "Songs",
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp),
            color = SoundvibeColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        ArrowUpRight(size = 18.dp, color = SoundvibeColors.TextMuted)
    }
}

/**
 * Every crate, as an editorial mosaic.
 *
 * Deliberately not a uniform grid. Repeating one tile size down the page turns a library into
 * a spreadsheet; varying the height, the fill and the emphasis makes it read as a shelf that
 * was arranged. The arrangement of each band is dealt by `mosaicShelf` rather than fixed, so the
 * rhythm never settles into a template the eye can predict.
 *
 * Four fills are in play — the accent, a surface, a faint wash and cover art — so no two
 * adjacent tiles carry the same weight. Empty cells are a fifth state and are drawn as
 * outlines only; see [GhostTile].
 */
@Composable
private fun CratesPane(
    crates: List<Playlist>,
    covers: Map<String, SongArtwork>,
    isSearching: Boolean,
    onClick: (Playlist) -> Unit,
) {
    if (crates.isEmpty()) {
        EmptyShelf(
            // "None" and "none matching" are different answers, and a screen that gave the
            // first one while a search was running would look like the crates had gone.
            message = if (isSearching) "No crates match that." else "No crates yet.",
        )
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        // Room for the floating transport drawn over this list.
        contentPadding = shelfContentPadding(bottom = 24.dp + LocalMiniPlayerInset.current),
    ) {
        mosaicShelf(
            items = crates,
            key = Playlist::id,
            tile = { crate, slot, height ->
                // A cover the user chose beats the one the crate happens to end with.
                CrateTile(crate, crate.coverUri ?: covers[crate.id], skinFor(slot), height, onClick)
            },
            wideRow = { crate -> WideCrateRow(crate, onClick) },
        )
    }
}

/** What a tile is filled with. */
private enum class TileSkin { Accent, Surface, Wash, Cover }

/**
 * The lightest fill in the set — a hair above the page, below [SoundvibeColors.Surface].
 *
 * This began as an accident. The old grid painted its rule colour on the parent, so a tile
 * that painted nothing showed 9% of it across its whole face. Drawing the rules per tile fixed
 * that and left the cell genuinely empty — which turned out to be the wrong look. The wash is
 * now deliberate, at the alpha it had when it was a bug.
 */
private const val WashAlpha = 0.09f

/** The bands the striped slot lays over its sleeve, and how much of them there is. */
private val StripeBand = 14.dp
private const val StripeFilterAlpha = 0.5f

/**
 * The fill for a slot on the shelf.
 *
 * Chosen by position rather than per crate, for the same reason the spans are: the mix is a
 * property of the *arrangement*, and hashing the crate would let two tiles of the same fill land
 * side by side. The first crate takes the accent, so the page opens on the user's colour.
 *
 * The cycle is five long against a shelf whose bands are two, three and six items wide, so the
 * fill and the shape drift against each other instead of locking into one repeating tile.
 */
private fun skinFor(slot: Int): TileSkin = when (slot % 5) {
    0 -> TileSkin.Accent
    1 -> TileSkin.Surface
    2 -> TileSkin.Wash
    3 -> TileSkin.Surface
    else -> TileSkin.Cover
}

@Composable
private fun CrateTile(
    crate: Playlist,
    cover: Any?,
    skin: TileSkin,
    height: Dp,
    onClick: (Playlist) -> Unit,
) {
    val accent = SoundvibeColors.Accent

    // The colour this tile is made of, which over a picture becomes the filter laid on it
    // rather than the fill behind it. The cover slot has none: it is the striped one, and its
    // stripes go over the picture the same way — see the filters below.
    val fill = when (skin) {
        TileSkin.Accent -> accent
        TileSkin.Surface -> SoundvibeColors.Surface
        TileSkin.Wash -> SoundvibeColors.Overlay
        TileSkin.Cover -> null
    }

    // On the accent tile both the name and the count come from one decision, so the small text
    // can never end up light on a light fill while the name is dark.
    val content = when {
        // Over a filtered picture the ink follows the filter, which is what the tile has been
        // pulled towards — and paper over the striped one, whose bands are laid on a
        // photograph rather than on the page.
        cover != null -> fill?.let(::readableOn) ?: Color.White
        skin == TileSkin.Accent -> readableOn(accent)
        else -> SoundvibeColors.TextPrimary
    }
    val muted = when {
        cover != null -> content.copy(alpha = 0.8f)
        // 70% of the ink on the accent, rather than the theme's muted grey, which is tuned for
        // the page and disappears against a saturated fill.
        skin == TileSkin.Accent -> content.copy(alpha = 0.7f)
        else -> SoundvibeColors.TextMuted
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .mosaicCell()
            .then(
                when (skin) {
                    TileSkin.Accent -> Modifier.background(accent)
                    TileSkin.Surface -> Modifier.background(SoundvibeColors.Surface)
                    TileSkin.Wash -> Modifier.background(
                        SoundvibeColors.Overlay.copy(alpha = WashAlpha),
                    )
                    TileSkin.Cover -> Modifier
                },
            )
            .gridEdges()
            .clickable { onClick(crate) },
    ) {
        if (cover != null) {
            // ArtworkFill rather than ArtworkImage: that one owns a square size, which is
            // wrong for a tile of arbitrary height. The stand-in is the design's own stripes
            // at the accent, so a crate whose art fails to load still reads as cover art.
            ArtworkFill(
                model = cover,
                placeholder = {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .diagonalStripes(
                                base = SoundvibeColors.Overlay.copy(alpha = 0.22f),
                                stripe = accent,
                                bandWidth = 14.dp,
                            ),
                    )
                },
                // The tile's own colour, over the whole picture rather than fading up from
                // the bottom of it. The slot that has no colour gets the bands instead, laid
                // over the sleeve at an alpha that leaves it visible through them.
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        fill?.let { Modifier.duotone(it) }
                            ?: Modifier.stripeFilter(accent, StripeBand, StripeFilterAlpha),
                    ),
            )
        }

        Box(modifier = Modifier.fillMaxSize().padding(TilePadding)) {
            // Over artwork the count is a third thing competing with the sleeve's own
            // lettering, and the sleeve wins that fight every time.
            if (cover == null) {
                Text(
                    text = trackCountLabel(crate.trackCount),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                    color = muted,
                    modifier = Modifier.align(Alignment.TopStart),
                )
                ArrowUpRight(
                    size = 18.dp,
                    color = muted,
                    modifier = Modifier.align(Alignment.TopEnd),
                )
            }

            Column(modifier = Modifier.align(Alignment.BottomStart)) {
                // Only on the striped slot. It used to mark the one tile that showed a
                // sleeve; now they all do, and four of them saying so is a caption repeated
                // until it means nothing.
                if (skin == TileSkin.Cover) {
                    Text(
                        text = "COVER ART",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            letterSpacing = 1.6.sp,
                        ),
                        // Always paper: the striped fill is accent-on-dark whatever the theme,
                        // so this one label does not follow the scheme.
                        color = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                }
                Text(
                    text = crate.name,
                    // The tile's whole point is that the name reads as cover lettering rather
                    // than as a caption.
                    style = MaterialTheme.typography.displaySmall.copy(
                        // A step down over artwork: 27sp was sized for a tile with nothing
                        // else on it, and a name that long now runs off the picture.
                        fontSize = if (cover != null) 20.sp else 27.sp,
                        lineHeight = if (cover != null) 22.sp else 28.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.8).sp,
                    ),
                    color = content,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * The full-width row that closes a block.
 *
 * A different shape on purpose: five tiles in a row start to read as wallpaper, and one row
 * laid across the page resets the eye before the pattern begins again.
 */
@Composable
private fun WideCrateRow(crate: Playlist, onClick: (Playlist) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(WideHeight)
            .mosaicCell()
            .background(SoundvibeColors.Surface)
            .gridEdges()
            .clickable { onClick(crate) }
            .padding(horizontal = TilePadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (crate.coverUri != null) {
            ArtworkImage(model = crate.coverUri, size = 76.dp, cornerRadius = 0.dp)
        } else {
            StripedArtwork(size = 76.dp, cornerRadius = 0.dp, bandWidth = 10.dp)
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = trackCountLabel(crate.trackCount),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                color = SoundvibeColors.TextMuted,
            )
            Text(
                text = crate.name,
                style = MaterialTheme.typography.displaySmall.copy(
                    fontSize = 27.sp,
                    lineHeight = 28.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.8).sp,
                ),
                color = SoundvibeColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
        }

        ArrowUpRight(size = 18.dp, color = SoundvibeColors.TextMuted)
    }
}

private fun trackCountLabel(count: Int): String =
    if (count == 1) "1 track" else "$count tracks"
