package com.hamgar.soundvibe.domain.model

/**
 * How the tiles of a shelf's grid are separated from one another.
 *
 * A property of the grid alone — in list mode there is nothing for it to say, which is why the
 * options sheet only offers it while the shelf is a grid.
 */
enum class ShelfGridStyle {
    /**
     * The design as drawn: tiles edge to edge, told apart by a hairline in the seam.
     *
     * The mosaic is built for this. Its blocks tessellate exactly, and a tile that paints
     * nothing at all is one of the four fills — both of which read as a single sheet of paper
     * ruled into cells rather than as a set of objects.
     */
    FLUSH,

    /**
     * Tiles held apart, each rounded.
     *
     * The same geometry with the seams opened up: every cell keeps the height the mosaic gave
     * it and gives back half a gap on each side, so the blocks still line up and only the
     * space between them changes. The hairlines go — a rule *and* a gap would be saying the
     * same thing twice — and each tile becomes an object with an edge of its own.
     */
    SPACED,
}
