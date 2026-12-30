package com.hamgar.soundvibe.feature.playlists

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hamgar.soundvibe.core.designsystem.component.LocalMiniPlayerInset
import com.hamgar.soundvibe.core.designsystem.component.ArrowUpRight
import com.hamgar.soundvibe.core.designsystem.component.ArtworkFill
import com.hamgar.soundvibe.core.designsystem.component.ArtworkImage
import com.hamgar.soundvibe.core.designsystem.component.RefreshBox
import com.hamgar.soundvibe.core.designsystem.component.SearchField
import com.hamgar.soundvibe.core.designsystem.component.SearchGlyph
import com.hamgar.soundvibe.core.designsystem.component.StripedArtwork
import com.hamgar.soundvibe.core.designsystem.component.TuneGlyph
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.domain.model.Album
import com.hamgar.soundvibe.domain.model.Playlist
import com.hamgar.soundvibe.domain.model.SongArtwork
import com.hamgar.soundvibe.domain.model.ShelfViewMode
import com.hamgar.soundvibe.feature.playlists.component.AlbumsList
import com.hamgar.soundvibe.feature.playlists.component.AlbumsPane
import com.hamgar.soundvibe.feature.playlists.component.CratesList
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
 * The Library overview and its playlist and album shelves. The standalone playlist shelf
 * uses its own view model so its search and options survive opening a playlist without
 * changing the Library overview.
 */
@Composable
fun PlaylistsScreen(
    onPlaylistClick: (Playlist) -> Unit,
    onAlbumClick: (Album) -> Unit,
    onOpenLikedSongs: () -> Unit,
    onOpenSongs: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenPlaylistShelf: () -> Unit,
    modifier: Modifier = Modifier,
    onBackFromPlaylistShelf: (() -> Unit)? = null,
    viewModel: PlaylistsViewModel = koinViewModel(
        key = if (onBackFromPlaylistShelf == null) null else "playlist-shelf",
    ),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    if (onBackFromPlaylistShelf == null && uiState.tab == CratesTab.CRATES) {
        LibraryOverview(
            state = uiState,
            onOpenLikedSongs = onOpenLikedSongs,
            onOpenSongs = onOpenSongs,
            onOpenDownloads = onOpenDownloads,
            onOpenAlbums = { viewModel.onTabSelected(CratesTab.ALBUMS) },
            onOpenPlaylistShelf = onOpenPlaylistShelf,
            onPlaylistClick = onPlaylistClick,
            onSearchToggle = viewModel::onToggleSearch,
            onQueryChange = viewModel::onQueryChange,
            onCreatePlaylist = viewModel::onCreatePlaylist,
            modifier = modifier,
        )
        return
    }

    // A Box so the options sheet can be drawn over the whole screen rather than inside the
    // column it configures.
    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth()
                    .padding(start = 16.dp, end = 18.dp, top = 40.dp, bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                BasicText(
                    text = uiState.tab.label.uppercase(),
                    style = MaterialTheme.typography.displayLarge.copy(
                        color = SoundvibeColors.TextPrimary,
                        lineHeight = TextUnit.Unspecified,
                        fontWeight = FontWeight.Black,
                    ),
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    autoSize = TextAutoSize.StepBased(minFontSize = 14.sp, maxFontSize = 32.sp),
                )
                TuneGlyph(
                    color = SoundvibeColors.TextPrimary,
                    modifier = Modifier.clickable(onClick = viewModel::onOpenOptions),
                )
                SearchGlyph(
                    color = SoundvibeColors.TextPrimary,
                    modifier = Modifier.clickable(onClick = viewModel::onToggleSearch),
                )
                Text(
                    text = "←",
                    fontSize = 34.sp,
                    color = SoundvibeColors.TextPrimary,
                    modifier = Modifier.clickable(
                        onClickLabel = "Back",
                        onClick = onBackFromPlaylistShelf ?: { viewModel.onTabSelected(CratesTab.CRATES) },
                    ),
                )
            }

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
 * Every crate, as an editorial mosaic.
 *
 * Deliberately not a uniform grid. Repeating one tile size down the page turns a library into
 * a spreadsheet; varying the height, the fill and the emphasis makes it read as a shelf that
 * was arranged. The arrangement of each band is dealt by `mosaicShelf` rather than fixed, so the
 * rhythm never settles into a template the eye can predict.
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
private enum class TileSkin { Surface, Wash, Cover }

/**
 * The lightest fill in the set — a hair above the page, below [SoundvibeColors.Surface].
 *
 * This began as an accident. The old grid painted its rule colour on the parent, so a tile
 * that painted nothing showed 9% of it across its whole face. Drawing the rules per tile fixed
 * that and left the cell genuinely empty — which turned out to be the wrong look. The wash is
 * now deliberate, at the alpha it had when it was a bug.
 */
private const val WashAlpha = 0.09f

private fun skinFor(slot: Int): TileSkin = when (slot % 5) {
    2 -> TileSkin.Wash
    4 -> TileSkin.Cover
    else -> TileSkin.Surface
}

@Composable
private fun CrateTile(
    crate: Playlist,
    cover: Any?,
    skin: TileSkin,
    height: Dp,
    onClick: (Playlist) -> Unit,
) {
    val content = if (cover == null) SoundvibeColors.TextPrimary else Color.White
    val shadow = if (cover == null) null else Shadow(color = Color.Black, blurRadius = 4f)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .mosaicCell()
            .then(
                when (skin) {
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
            ArtworkFill(
                model = cover,
                placeholder = {},
                modifier = Modifier.fillMaxSize(),
            )
        }

        Box(modifier = Modifier.fillMaxSize().padding(TilePadding)) {
            // Over artwork the count is a third thing competing with the sleeve's own
            // lettering, and the sleeve wins that fight every time.
            if (cover == null) {
                Text(
                    text = trackCountLabel(crate.trackCount),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                    color = SoundvibeColors.TextMuted,
                    modifier = Modifier.align(Alignment.TopStart),
                )
                ArrowUpRight(
                    size = 18.dp,
                    color = SoundvibeColors.TextMuted,
                    modifier = Modifier.align(Alignment.TopEnd),
                )
            }

            Column(modifier = Modifier.align(Alignment.BottomStart)) {
                if (skin == TileSkin.Cover) {
                    Text(
                        text = "COVER ART",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            letterSpacing = 1.6.sp,
                        ),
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
                        shadow = shadow,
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
