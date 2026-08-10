package com.hamgar.soundvibe.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.sqrt

private val StripeDark = Color(0xFF17171C)
private val StripeLight = Color(0xFF1F1F26)

/**
 * 45° diagonal stripes behind whatever this is applied to — the design's
 *
 * ```css
 * repeating-linear-gradient(45deg, STRIPE 0 14px, BASE 14px 28px)
 * ```
 *
 * This is a background, not a drawing: one hard-stop gradient tiled forever, which is exactly
 * what the CSS is. `TileMode.Repeated` does the repeating, and the duplicated stops at the
 * midpoint (`stripe` ending and `base` starting at the same offset) give the hard edge — a
 * gradient with two stops would fade between the colours instead of banding.
 *
 * The brush spans **one full period** rather than the layout: `start` to `end` is 2×[bandWidth]
 * measured along the 45° axis, and the tiling covers the rest. That is why nothing here needs
 * the node's width or height, and why the stripes stay in register across boxes of different
 * sizes.
 *
 * A modifier rather than a composable because the design uses this at three unrelated scales —
 * 6dp bands on a 46dp song thumbnail, 5dp on a 34dp friend avatar, 14dp across the full-bleed
 * deck sleeves — and at every one of them it backs something that already has its own size and
 * content. `drawWithCache` rebuilds the brush only when the density or the colours change, not
 * per frame.
 */
fun Modifier.diagonalStripes(
    base: Color,
    stripe: Color,
    bandWidth: Dp,
): Modifier = drawWithCache {
    // CSS measures the band along the gradient axis, which runs at 45° to both axes — so a
    // period of 2*band along it is 2*band/√2 on each of x and y. Negative y because CSS's
    // 45deg points up-and-right while the canvas has y growing downward; that is what puts the
    // stripes themselves on the "\" diagonal.
    val period = bandWidth.toPx() * 2f / sqrt(2f)
    val brush = Brush.linearGradient(
        colorStops = arrayOf(0f to stripe, 0.5f to stripe, 0.5f to base, 1f to base),
        start = Offset.Zero,
        end = Offset(period, -period),
        tileMode = TileMode.Repeated,
    )
    onDrawBehind { drawRect(brush) }
}

/**
 * The "no cover art yet" placeholder — [diagonalStripes] at the thumbnail size and colours,
 * matching `repeating-linear-gradient(45deg, #1f1f26 0 6px, #17171c 6px 12px)` in the design.
 *
 * Used wherever a track has no artwork (song rows, the mini player). Playlists and friend
 * avatars use flat tints from [placeholderArtworkColor] instead, so the two kinds of
 * missing image stay visually distinct.
 */
@Composable
fun StripedArtwork(
    modifier: Modifier = Modifier,
    size: Dp = 46.dp,
    cornerRadius: Dp = 9.dp,
    bandWidth: Dp = 6.dp,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .diagonalStripes(base = StripeDark, stripe = StripeLight, bandWidth = bandWidth),
    )
}
