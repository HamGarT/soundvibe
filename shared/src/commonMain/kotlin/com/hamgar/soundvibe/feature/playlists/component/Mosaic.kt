package com.hamgar.soundvibe.feature.playlists.component

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.domain.model.ShelfGridStyle

/**
 * The mosaic both shelves of the Crates screen are laid out on.
 *
 * One geometry, two kinds of thing in it. The unit, the spans and the rules are identical for
 * crates and albums so that switching tabs re-fills a shelf rather than replacing it with a
 * differently-shaped screen; what a tile is *filled* with is each pane's own business.
 *
 * The arrangement itself is not one block on repeat — see [Patterns] and [planFor].
 */

/** One grid row's worth of height. A tall tile is two of these plus the rule between them. */
internal val UnitHeight = 150.dp

/** The full-width tile that closes a block. Shorter than a unit — it is a row, not a tile. */
internal val WideHeight = 112.dp

internal val TilePadding = 16.dp

/**
 * One horizontal band of the mosaic, and how many items it swallows.
 *
 * Bands rather than free-floating spans: every one of these fills the width exactly, so a shelf
 * built out of them tessellates by construction. A layout that placed spans independently —
 * hashing each item to decide its own size — would leave holes wherever two tall tiles landed
 * side by side, which is the failure mode this design is shaped to avoid.
 */
private enum class MosaicRow(val itemCount: Int) {
    /** Two half-width tiles, one unit tall. */
    PAIR(2),

    /** A double-height tile on the left, two singles stacked beside it. */
    TALL_LEFT(3),

    /** The mirror of [TALL_LEFT]. */
    TALL_RIGHT(3),

    /** One tile across both columns, double height — the loudest thing the mosaic can do. */
    HERO(1),

    /** The full-width row: cover, name, arrow. Shorter than a tile, and shaped like a line of a
     *  list rather than a panel, which is what resets the eye between bands. */
    WIDE(1),
}

/**
 * The arrangements a block can take.
 *
 * The screen used to be one of these — `TALL_LEFT, PAIR, WIDE` — repeating forever, which reads
 * as wallpaper by the second screenful: once you have seen the tall tile land top-left twice,
 * you stop looking at the shelf and start seeing the template.
 *
 * Every entry still fills its width exactly, so mixing them cannot break the grid. They differ
 * in *rhythm*: where the double-height tile falls, which side it falls on, how many plain pairs
 * separate two loud bands, and whether the block ends on a wide row or runs straight into the
 * next one.
 */
private val Patterns: List<List<MosaicRow>> = listOf(
    listOf(MosaicRow.TALL_LEFT, MosaicRow.PAIR, MosaicRow.WIDE),
    listOf(MosaicRow.PAIR, MosaicRow.TALL_RIGHT, MosaicRow.WIDE),
    listOf(MosaicRow.WIDE, MosaicRow.PAIR, MosaicRow.TALL_LEFT),
    listOf(MosaicRow.TALL_RIGHT, MosaicRow.PAIR),
    listOf(MosaicRow.HERO, MosaicRow.PAIR),
    listOf(MosaicRow.PAIR, MosaicRow.WIDE, MosaicRow.PAIR),
    listOf(MosaicRow.TALL_LEFT, MosaicRow.TALL_RIGHT),
    listOf(MosaicRow.PAIR, MosaicRow.HERO),
)

/**
 * Which arrangement each block takes, for a shelf of [itemCount] items.
 *
 * Deterministic, not random. The same shelf must lay out the same way every time it is
 * composed — a genuinely random draw would deal a new arrangement on every scroll back up,
 * which is not "varied", it is broken. [seed] comes from the shelf's own contents, so two
 * different shelves get different rhythms while either one stays put. Adding or removing an
 * album does re-deal the page below it; that is the price of not storing a layout for a list
 * that is itself derived, and it only happens on a rescan.
 *
 * A plain LCG rather than `kotlin.random.Random`: this needs to be stable across platforms and
 * across releases, and it is choosing between eight arrangements, not generating entropy.
 *
 * No arrangement follows itself. Back-to-back repeats are exactly the thing being designed
 * away, and with eight patterns a straight draw would still show one about an eighth of the
 * time.
 */
private fun planFor(itemCount: Int, seed: Int): List<List<MosaicRow>> {
    val plan = mutableListOf<List<MosaicRow>>()
    var placed = 0
    var previous = -1
    var state = seed

    while (placed < itemCount) {
        state = state * 1664525 + 1013904223
        var index = ((state ushr 16) and 0x7FFF) % Patterns.size
        if (index == previous) index = (index + 1) % Patterns.size
        previous = index

        val pattern = Patterns[index]
        plan += pattern
        placed += pattern.sumOf { it.itemCount }
    }

    return plan
}

/**
 * Lays [items] out as the mosaic, one lazy item per block.
 *
 * [tile] draws a panel and [wideRow] draws the full-width line; both are handed a real item,
 * never null, because empty cells are drawn as [GhostTile]s here rather than being each pane's
 * problem. [tile] is also given a running slot ordinal, which is what lets the crates shelf
 * cycle its four fills independently of where a tile happens to land.
 *
 * Blocks are keyed on their first item, so inserting an album re-keys from that point down
 * rather than invalidating the whole shelf.
 */
internal fun <T : Any> LazyListScope.mosaicShelf(
    items: List<T>,
    key: (T) -> Any,
    tile: @Composable (item: T, slot: Int, height: Dp) -> Unit,
    wideRow: @Composable (item: T) -> Unit,
) {
    val plan = planFor(items.size, seed = items.size * 31 + (items.firstOrNull()?.let(key)?.hashCode() ?: 0))

    var consumed = 0
    plan.forEach { rows ->
        val size = rows.sumOf { it.itemCount }
        val start = consumed
        // Padded to the full block, so a short shelf still lays out as a complete mosaic — the
        // leftover cells become outlines rather than a ragged edge that reads as a failed load.
        val window = List(size) { items.getOrNull(start + it) }
        consumed += size

        item(key = window.first()?.let(key) ?: "mosaic-tail-$start") {
            MosaicBlock(
                rows = rows,
                window = window,
                slotStart = start,
                tile = tile,
                wideRow = wideRow,
            )
        }
    }
}

@Composable
private fun <T : Any> MosaicBlock(
    rows: List<MosaicRow>,
    window: List<T?>,
    slotStart: Int,
    tile: @Composable (item: T, slot: Int, height: Dp) -> Unit,
    wideRow: @Composable (item: T) -> Unit,
) {
    // A cursor rather than an index computed per row: the rows have different appetites, so
    // where one starts depends on everything before it.
    var cursor = 0

    @Composable
    fun cell(offset: Int, height: Dp) {
        val item = window[cursor + offset]
        if (item == null) GhostTile(height) else tile(item, slotStart + cursor + offset, height)
    }

    Column {
        rows.forEach { row ->
            when (row) {
                MosaicRow.PAIR -> Row(modifier = Modifier.fillMaxWidth()) {
                    Box(modifier = Modifier.weight(1f)) { cell(0, UnitHeight) }
                    Box(modifier = Modifier.weight(1f)) { cell(1, UnitHeight) }
                }

                MosaicRow.TALL_LEFT -> Row(modifier = Modifier.fillMaxWidth()) {
                    Box(modifier = Modifier.weight(1f)) { cell(0, UnitHeight * 2) }
                    Column(modifier = Modifier.weight(1f)) {
                        cell(1, UnitHeight)
                        cell(2, UnitHeight)
                    }
                }

                MosaicRow.TALL_RIGHT -> Row(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.weight(1f)) {
                        cell(0, UnitHeight)
                        cell(1, UnitHeight)
                    }
                    Box(modifier = Modifier.weight(1f)) { cell(2, UnitHeight * 2) }
                }

                MosaicRow.HERO -> cell(0, UnitHeight * 2)

                MosaicRow.WIDE -> {
                    val item = window[cursor]
                    if (item == null) GhostTile(WideHeight) else wideRow(item)
                }
            }
            cursor += row.itemCount
        }
    }
}

/**
 * Which grid style the shelf below is being drawn in.
 *
 * A composition local rather than a parameter threaded through the panes: every tile, every
 * empty cell and every wide row needs it, and they are reached through the `tile` and
 * `wideRow` lambdas [mosaicShelf] calls. Passing it down would mean a new argument on each of
 * those and on [GhostTile], to say the same thing to all of them.
 */
internal val LocalShelfGridStyle = compositionLocalOf { ShelfGridStyle.FLUSH }

/** The full gap between two spaced tiles — half of it comes from each side. */
private val CellGap = 10.dp
private val CellRadius = 18.dp

/**
 * A shelf's content padding, with [bottom] for the floating transport and the sides set by the
 * grid style.
 *
 * Spaced tiles each give back half a gap, so on their own the outermost ones would sit half a
 * gap from the screen edge — tighter than the space between them, which reads as the grid
 * having drifted off-centre. The other half comes from here. Flush tiles are full-bleed by
 * design and get nothing.
 */
@Composable
internal fun shelfContentPadding(bottom: Dp): PaddingValues = when (LocalShelfGridStyle.current) {
    ShelfGridStyle.FLUSH -> PaddingValues(bottom = bottom)
    ShelfGridStyle.SPACED -> PaddingValues(start = CellGap / 2, end = CellGap / 2, bottom = bottom)
}

/**
 * What a cell does with the box the mosaic gave it, before anything is painted into it.
 *
 * Applied ahead of the fill so the rounding actually clips it — a `clip` after a `background`
 * rounds nothing, and one of the fills is an image drawn as a child, which the same clip has
 * to catch.
 *
 * The height stays exactly what the mosaic assigned: the gap is taken *out* of the cell rather
 * than added around it, so blocks keep tessellating and the two styles scroll identically.
 */
@Composable
internal fun Modifier.mosaicCell(): Modifier = when (LocalShelfGridStyle.current) {
    ShelfGridStyle.FLUSH -> this
    ShelfGridStyle.SPACED -> padding(CellGap / 2).clip(RoundedCornerShape(CellRadius))
}

/**
 * The grid lines, drawn *inside* each tile along its bottom and end edges rather than as gaps
 * the parent shows through.
 *
 * The gap trick the crates row on Home uses cannot work here, because some of the fills are
 * "paint nothing" — a tile that does not paint would show the parent's rule colour across its
 * whole face instead of only in the seam, turning every empty cell into a faint wash. Drawing
 * the edges per tile keeps an unpainted cell genuinely unpainted, and neighbouring tiles share
 * one line rather than stacking two — the same reason HTML tables have `border-collapse`.
 *
 * Nothing is drawn in [ShelfGridStyle.SPACED]: there is no seam to rule once the tiles are
 * apart, and a line along the edge of a rounded tile would cut across its corners.
 */
private val Rule = 1.dp
private const val RuleAlpha = 0.14f

@Composable
internal fun Modifier.gridEdges(): Modifier {
    if (LocalShelfGridStyle.current == ShelfGridStyle.SPACED) return this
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

/**
 * An empty cell: the grid lines and nothing else.
 *
 * There to stop a small library reading as a broken page. Three items in a layout built around a
 * six-cell block leave half of it blank, and blank space at the bottom of a screen looks like
 * content that failed to load — whereas an outlined cell looks like a shelf with room on it.
 *
 * Deliberately inert. It is scenery, and making it tappable would promise a "new crate" flow
 * that does not exist yet; a cell that swallowed taps silently would be worse than one that
 * plainly is not a control.
 */
@Composable
internal fun GhostTile(height: Dp) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .mosaicCell()
            .ghostOutline()
            .gridEdges(),
    )
}

/**
 * The outline a spaced empty cell needs, since it has no rule to be drawn by.
 *
 * Flush ghosts are defined entirely by [gridEdges] — the shelf's own lines are what makes an
 * empty cell read as a cell. Once the tiles are apart there are no lines, and a ghost would be
 * nothing at all: a hole in the shelf rather than room on it.
 */
@Composable
private fun Modifier.ghostOutline(): Modifier =
    if (LocalShelfGridStyle.current == ShelfGridStyle.FLUSH) {
        this
    } else {
        border(Rule, SoundvibeColors.Overlay.copy(alpha = RuleAlpha), RoundedCornerShape(CellRadius))
    }
