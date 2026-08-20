package com.hamgar.soundvibe.domain.model

/**
 * How a shelf on the Crates screen is laid out.
 *
 * Kept per shelf, not once for the screen: the switch sits in the masthead the two share, but
 * it answers a question about the shelf underneath it. The two are not the same object — a
 * handful of crates the user named themselves reads well as a mosaic, while a device's worth
 * of albums is often something to scan down by name — so the answer is allowed to differ, and
 * each shelf keeps the one it was given.
 */
enum class ShelfViewMode {
    /** The mosaic of crates and the two-up album grid: the designed layouts. */
    GRID,

    /**
     * Rows in the shape of the Songs list.
     *
     * There for scanning rather than browsing: a grid is faster to look at, a list is faster
     * to read down when you already know the name you are after.
     */
    LIST,
    ;

    val other: ShelfViewMode get() = if (this == GRID) LIST else GRID
}
