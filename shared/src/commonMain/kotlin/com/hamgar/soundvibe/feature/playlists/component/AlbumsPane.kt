package com.hamgar.soundvibe.feature.playlists.component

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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hamgar.soundvibe.core.designsystem.component.ArrowUpRight
import com.hamgar.soundvibe.core.designsystem.component.ArtworkFill
import com.hamgar.soundvibe.core.designsystem.component.ArtworkImage
import com.hamgar.soundvibe.core.designsystem.component.LocalMiniPlayerInset
import com.hamgar.soundvibe.core.designsystem.component.StripedArtwork
import com.hamgar.soundvibe.core.designsystem.component.diagonalStripes
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.core.designsystem.theme.readableOn
import com.hamgar.soundvibe.domain.model.Album

/**
 * Every album, on the same mosaic the crates are laid out on.
 *
 * Same block, same spans, same rules — the geometry in `Mosaic.kt` — so switching tabs re-fills
 * the shelf instead of swapping in a differently-shaped screen.
 *
 * The fills are the crates shelf's four, weighted the other way: mostly cover art, with the
 * accent, the surface and the wash scattered through it — see [skinFor]. An album arrives with a
 * picture designed to be how you recognise it, so art leads; but a page of nothing but other
 * people's artwork has no colour of its own and no quiet cells for the eye to rest in, and the
 * flat tiles are what make the loud ones read as loud.
 *
 * On a cover tile the caption sits on somebody else's artwork, which makes legibility the whole
 * problem — hence the scrim, and hence paper-white type there regardless of the theme. The flat
 * tiles use the page's own ink, as the crate tiles do.
 */
@Composable
internal fun AlbumsPane(
    albums: List<Album>,
    isSearching: Boolean,
    onAlbumClick: (Album) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (albums.isEmpty()) {
        EmptyShelf(
            // As on the crates shelf: an empty search result is not an empty library.
            message = if (isSearching) "No albums match that." else "No albums yet.",
            modifier = modifier,
        )
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        // Room for the floating transport drawn over this list.
        contentPadding = shelfContentPadding(bottom = 24.dp + LocalMiniPlayerInset.current),
    ) {
        mosaicShelf(
            items = albums,
            key = Album::id,
            tile = { album, slot, height ->
                AlbumTile(album, skinFor(slot, hasCover = album.cover != null), height, onAlbumClick)
            },
            wideRow = { album -> WideAlbumRow(album, onAlbumClick) },
        )
    }
}

/**
 * How much of the tile the scrim covers, and how dark it gets at the bottom.
 *
 * Bottom-weighted rather than a flat wash over the whole face: a uniform veil would dull the
 * art everywhere to protect two lines of type that only occupy the last third. This leaves the
 * top of the sleeve — where the art usually is — untouched.
 */
private const val ScrimStart = 0.42f
private const val ScrimAlpha = 0.72f

/** As on a crate tile, so the two shelves count the same way. */
private fun trackCountLabel(count: Int): String =
    if (count == 1) "1 track" else "$count tracks"

/** The lightest fill in the set — a hair above the page, below [SoundvibeColors.Surface]. */
private const val WashAlpha = 0.09f

/** What an album tile is filled with. The crates shelf's four, in the opposite proportion. */
private enum class AlbumSkin { Cover, Accent, Surface, Wash }

/**
 * The fill for a slot on the album shelf.
 *
 * Seven long against a shelf whose bands are two, three and six items wide, so the colour and
 * the shape drift against each other rather than lining up into a visible template — the same
 * trick the crates shelf plays with a cycle of five. Four of the seven are cover art, and the
 * three flat tiles are spread across the cycle rather than bunched, so a screenful lands two or
 * three of them without ever putting two side by side.
 *
 * An album with **no** cover always takes a flat fill rather than the striped stand-in. The
 * stripes were designed to say "art that has not loaded"; on a shelf where most tiles really are
 * art, a screen of them reads as a broken page, whereas a coloured tile reads as a choice.
 */
private fun skinFor(slot: Int, hasCover: Boolean): AlbumSkin {
    val skin = when (slot % 7) {
        1 -> AlbumSkin.Accent
        4 -> AlbumSkin.Surface
        6 -> AlbumSkin.Wash
        else -> AlbumSkin.Cover
    }
    if (skin != AlbumSkin.Cover || hasCover) return skin
    // Coverless, and the cycle wanted art here. Alternate the two quiet fills rather than
    // dropping every one of them onto the accent, which would make a badly-tagged library
    // look like a wall of brand colour.
    return if (slot % 2 == 0) AlbumSkin.Surface else AlbumSkin.Wash
}

@Composable
private fun AlbumTile(album: Album, skin: AlbumSkin, height: Dp, onClick: (Album) -> Unit) {
    val accent = SoundvibeColors.Accent
    val isCover = skin == AlbumSkin.Cover

    // Both lines come from one decision, so the small label can never end up light on a light
    // fill while the title is dark.
    val ink = when {
        // Paper on both themes: what is behind it is artwork, not the page, so the scheme's ink
        // colour has nothing to do with what reads here.
        isCover -> Color.White
        skin == AlbumSkin.Accent -> readableOn(accent)
        else -> SoundvibeColors.TextPrimary
    }
    val muted = when {
        isCover -> Color.White.copy(alpha = 0.85f)
        // 70% of the ink on the accent, rather than the theme's muted grey, which is tuned for
        // the page and disappears against a saturated fill.
        skin == AlbumSkin.Accent -> ink.copy(alpha = 0.7f)
        else -> SoundvibeColors.TextMuted
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .mosaicCell()
            .then(
                when (skin) {
                    AlbumSkin.Cover -> Modifier
                    AlbumSkin.Accent -> Modifier.background(accent)
                    AlbumSkin.Surface -> Modifier.background(SoundvibeColors.Surface)
                    AlbumSkin.Wash -> Modifier.background(
                        SoundvibeColors.Overlay.copy(alpha = WashAlpha),
                    )
                },
            )
            .gridEdges()
            .clickable { onClick(album) },
    ) {
        if (isCover) {
            // ArtworkFill rather than ArtworkImage: that one owns a square size, which is wrong
            // for a tile of arbitrary height. The stand-in is the design's own stripes at the
            // accent — reached only when art was expected and failed to load, since an album
            // known to have none was given a flat fill by skinFor.
            ArtworkFill(
                model = album.cover,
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
                modifier = Modifier.fillMaxSize(),
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            ScrimStart to Color.Transparent,
                            1f to Color.Black.copy(alpha = ScrimAlpha),
                        ),
                    ),
            )
        }

        Box(modifier = Modifier.fillMaxSize().padding(TilePadding)) {
            ArrowUpRight(
                size = 18.dp,
                color = if (isCover) Color.White.copy(alpha = 0.8f) else muted,
                modifier = Modifier.align(Alignment.TopEnd),
            )

            // Only on a flat tile: over artwork the count is a third line competing with the
            // sleeve, and the artist above the title already says whose record this is.
            if (!isCover) {
                Text(
                    text = trackCountLabel(album.songs.size),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                    color = muted,
                    modifier = Modifier.align(Alignment.TopStart),
                )
            }

            Column(modifier = Modifier.align(Alignment.BottomStart)) {
                Text(
                    text = album.artist.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        letterSpacing = 1.6.sp,
                    ),
                    color = muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
                Text(
                    text = album.title,
                    // The tile's whole point is that the name reads as cover lettering rather
                    // than as a caption — the same type the crate tiles carry, one size down on
                    // the single-height tiles so a long title still fits in two lines.
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontSize = if (height > UnitHeight) 24.sp else 20.sp,
                        lineHeight = if (height > UnitHeight) 26.sp else 22.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.8).sp,
                    ),
                    color = ink,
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
 * A different shape on purpose: five tiles in a row start to read as wallpaper, and one row laid
 * across the page resets the eye before the pattern begins again. Unlike the tiles, this one
 * sets its type on the page's own surface, so it uses the theme's ink.
 */
@Composable
private fun WideAlbumRow(album: Album, onClick: (Album) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(WideHeight)
            .mosaicCell()
            .background(SoundvibeColors.Surface)
            .gridEdges()
            .clickable { onClick(album) }
            .padding(horizontal = TilePadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (album.cover != null) {
            ArtworkImage(model = album.cover, size = 76.dp, cornerRadius = 0.dp)
        } else {
            StripedArtwork(size = 76.dp, cornerRadius = 0.dp, bandWidth = 10.dp)
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = album.artist,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                color = SoundvibeColors.TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = album.title,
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
