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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
import com.hamgar.soundvibe.core.designsystem.component.StripedArtwork
import com.hamgar.soundvibe.core.designsystem.component.diagonalStripes
import com.hamgar.soundvibe.core.designsystem.component.ScreenHeader
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.core.designsystem.theme.readableOn
import com.hamgar.soundvibe.domain.model.Playlist
import org.koin.compose.viewmodel.koinViewModel

/** One grid row's worth of height. A tall tile is two of these plus the rule between them. */
private val UnitHeight = 150.dp

/** The full-width tile that closes each block. Shorter than a unit — it is a row, not a tile. */
private val WideHeight = 112.dp

/**
 * The grid lines, drawn *inside* each tile along its bottom and end edges rather than as gaps
 * the parent shows through.
 *
 * The gap trick the crates grid on Home uses cannot work here, because two of the fills are
 * "paint nothing" — a tile that does not paint would show the parent's rule colour across its
 * whole face instead of only in the seam, turning every empty cell into a faint wash. Drawing
 * the edges per tile keeps an unpainted cell genuinely unpainted, and neighbouring tiles share
 * one line rather than stacking two.
 */
private val Rule = 1.dp
private const val RuleAlpha = 0.14f

private val TilePadding = 16.dp

/**
 * How many crates make up one repeat of the mosaic.
 *
 * Five in the two-column block plus the wide row that closes it. The pattern is keyed to
 * *position*, not to the crate, so the layout always tessellates: hashing the id would decide
 * spans independently of their neighbours and leave holes wherever two tall tiles landed side
 * by side.
 */
private const val BlockSize = 6

/**
 * Every crate, as an editorial mosaic.
 *
 * Deliberately not a uniform grid. Repeating one tile size down the page turns a library into
 * a spreadsheet; varying the height, the fill and the emphasis makes it read as a shelf that
 * was arranged. The block repeats every [BlockSize] crates, so the rhythm is regular without
 * any single row being predictable.
 *
 * Four fills are in play — the accent, a surface, a faint wash and cover art — so no two
 * adjacent tiles carry the same weight. Empty cells are a fifth state and are drawn as
 * outlines only; see [GhostTile].
 */
@Composable
fun PlaylistsScreen(
    onPlaylistClick: (Playlist) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PlaylistsViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Column(modifier = modifier.fillMaxSize()) {
        // Its own header, like every other screen. This was the last one falling back to the
        // generic app bar — and that bar was also the last thing drawing a back arrow on what
        // is now a top-level tab.
        ScreenHeader(title = "Crates", onBack = null)

        Box(modifier = Modifier.fillMaxSize()) {
            if (uiState.playlists.isEmpty()) {
                Text(
                    text = "No crates yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SoundvibeColors.TextSecondary,
                    modifier = Modifier.align(Alignment.Center).padding(24.dp),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    // Room for the floating transport drawn over this list.
                    contentPadding = PaddingValues(bottom = 24.dp + LocalMiniPlayerInset.current),
                ) {
                    uiState.playlists.chunked(BlockSize).forEach { block ->
                        item(key = block.first().id) {
                            // Padded to a whole block, so a short list still lays out as a
                            // complete mosaic — the empty cells become outlines. See GhostTile.
                            CrateBlock(
                                crates = List(BlockSize) { block.getOrNull(it) },
                                onClick = onPlaylistClick,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * One repeat: a two-column mosaic of five slots, then a full-width row.
 *
 * [crates] is always [BlockSize] long and may hold nulls, which become [GhostTile]s. That is
 * what lets three crates still fill a screen: the arrangement is fixed, and only some of its
 * cells happen to have something in them.
 *
 * The columns balance exactly — left is a double-height tile plus a single, right is three
 * singles — because the grid lines are drawn inside the tiles rather than as gaps between
 * them, so there is no seam width to account for on one side and not the other.
 */
@Composable
private fun CrateBlock(crates: List<Playlist?>, onClick: (Playlist) -> Unit) {
    Column {
        Row(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.weight(1f)) {
                Slot(crates[0], slot = 0, height = UnitHeight * 2, onClick = onClick)
                Slot(crates[3], slot = 3, height = UnitHeight, onClick = onClick)
            }
            Column(modifier = Modifier.weight(1f)) {
                Slot(crates[1], slot = 1, height = UnitHeight, onClick = onClick)
                Slot(crates[2], slot = 2, height = UnitHeight, onClick = onClick)
                Slot(crates[4], slot = 4, height = UnitHeight, onClick = onClick)
            }
        }

        val wide = crates[5]
        if (wide != null) WideCrateRow(wide, onClick) else GhostTile(WideHeight)
    }
}

@Composable
private fun Slot(crate: Playlist?, slot: Int, height: Dp, onClick: (Playlist) -> Unit) {
    if (crate == null) GhostTile(height) else CrateTile(crate, skinFor(slot), height, onClick)
}

/**
 * An empty cell: the grid lines and nothing else.
 *
 * There to stop a small library reading as a broken page. Three crates in a layout built
 * around a six-cell block leave half of it blank, and blank space at the bottom of a screen
 * looks like content that failed to load — whereas an outlined cell looks like a shelf with
 * room on it.
 *
 * Deliberately inert. It is scenery, and making it tappable would promise a "new crate" flow
 * that does not exist yet; a cell that swallowed taps silently would be worse than one that
 * plainly is not a control.
 */
@Composable
private fun GhostTile(height: Dp) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .gridEdges(),
    )
}

/**
 * The bottom and end grid lines.
 *
 * Two edges rather than four so neighbours share a line instead of stacking two — the same
 * reason HTML tables have `border-collapse`.
 */
@Composable
private fun Modifier.gridEdges(): Modifier {
    val color = SoundvibeColors.Overlay.copy(alpha = RuleAlpha)
    return drawWithContent {
        drawContent()
        val line = Rule.toPx()
        drawRect(
            color = color,
            topLeft = Offset(0f, size.height - line),
            size = Size(size.width, line),
        )
        drawRect(
            color = color,
            topLeft = Offset(size.width - line, 0f),
            size = Size(line, size.height),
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

/**
 * The fill for a slot in the block.
 *
 * Fixed per position rather than chosen per crate, for the same reason the spans are: the mix
 * is a property of the *arrangement*. The accent lands on the tall tile, so the page opens on
 * the user's colour at the largest size on screen.
 */
private fun skinFor(slot: Int): TileSkin = when (slot) {
    0 -> TileSkin.Accent
    1 -> TileSkin.Surface
    2 -> TileSkin.Wash
    3 -> TileSkin.Surface
    else -> TileSkin.Cover
}

@Composable
private fun CrateTile(
    crate: Playlist,
    skin: TileSkin,
    height: Dp,
    onClick: (Playlist) -> Unit,
) {
    val accent = SoundvibeColors.Accent
    val isCover = skin == TileSkin.Cover

    // On the accent tile both the name and the count come from one decision, so the small text
    // can never end up light on a light fill while the name is dark.
    val content = when (skin) {
        TileSkin.Accent -> readableOn(accent)
        else -> SoundvibeColors.TextPrimary
    }
    val muted = when (skin) {
        // 70% of the ink on the accent, rather than the theme's muted grey, which is tuned for
        // the page and disappears against a saturated fill.
        TileSkin.Accent -> content.copy(alpha = 0.7f)
        else -> SoundvibeColors.TextMuted
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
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
        if (isCover) {
            // ArtworkFill rather than ArtworkImage: that one owns a square size, which is
            // wrong for a tile of arbitrary height. The stand-in is the design's own stripes
            // at the accent, so a crate with no cover still reads as cover art.
            ArtworkFill(
                model = crate.coverUri,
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
        }

        Box(modifier = Modifier.fillMaxSize().padding(TilePadding)) {
            if (!isCover) {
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
                if (isCover) {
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
                        fontSize = if (isCover) 20.sp else 27.sp,
                        lineHeight = if (isCover) 22.sp else 28.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.8).sp,
                    ),
                    color = if (isCover) Color.White else content,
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
