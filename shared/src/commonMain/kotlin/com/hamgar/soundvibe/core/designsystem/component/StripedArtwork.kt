package com.hamgar.soundvibe.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.sqrt

private val StripeDark = Color(0xFF17171C)
private val StripeLight = Color(0xFF1F1F26)

/**
 * The "no cover art yet" placeholder — 45° diagonal stripes, matching
 * `repeating-linear-gradient(45deg, #1f1f26 0 6px, #17171c 6px 12px)` in the design.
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
    Canvas(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius)),
    ) {
        drawRect(color = StripeDark)

        // CSS measures band widths along the gradient axis, i.e. perpendicular to the
        // stripes. A stroke's width is already perpendicular to its line, so the band width
        // maps straight across — but the *spacing along x* has to be divided by cos(45°) to
        // keep the perpendicular gap equal to one band.
        val band = bandWidth.toPx()
        val xStep = band * 2f * sqrt(2f)
        val h = this.size.height
        var x = -h
        while (x < this.size.width + h) {
            drawLine(
                color = StripeLight,
                start = Offset(x, 0f),
                end = Offset(x + h, h),
                strokeWidth = band,
            )
            x += xStep
        }
    }
}
