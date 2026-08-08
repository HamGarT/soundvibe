package com.hamgar.soundvibe.core.designsystem.component

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val RecordBlack = Color(0xFF101013)
private val GrooveLight = Color(0xFF2E2E34)
private val GrooveDark = Color(0xFF1A1A1F)


/**
 * The record. Grooves are drawn as concentric strokes rather than an image so it scales
 * cleanly from the 72dp "now spinning" thumbnail to the full-size platter on the turntable
 * screen without a set of raster assets.
 *
 * The spin is driven by an infinite transition that always runs; when [isSpinning] is false
 * the rotation is simply not applied. Keeping the transition alive (rather than starting and
 * stopping it) means resuming playback picks up from a live angle instead of snapping back
 * to zero.
 *
 * [secondsPerRevolution] defaults to a real 33⅓ RPM turntable — 1.8s per revolution.
 */
private val RecordBase = Color(0xFF0F0F12)
private val GrooveLine = Color.White.copy(alpha = 0.075f)
private val LabelWhite = Color(0xFFE8E8EC)

@Composable
fun VinylRecord(
    modifier: Modifier = Modifier,
    size: Dp = 72.dp,
    isSpinning: Boolean = false,
    secondsPerRevolution: Float = 3.1f,
) {
    val transition = rememberInfiniteTransition(label = "vinyl")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween((secondsPerRevolution * 1000).toInt(), easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "vinyl-angle",
    )

    Canvas(
        modifier = modifier
            .size(size)
            .graphicsLayer { rotationZ = if (isSpinning) angle else 0f },
    ) {
        val radius = this.size.minDimension / 2f
        val center = this.center

        drawCircle(color = RecordBase, radius = radius, center = center)
        val spacing = radius * 0.083f
        val strokePx = radius * 0.024f
        var r = spacing
        while (r < radius) {
            drawCircle(GrooveLine, radius = r, center = center, style = Stroke(strokePx))
            r += spacing
        }
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0f to Color(0x803A3A42),
                    0.22f to Color(0x803A3A42),
                    0.55f to Color(0x470C0C0F),
                    1f to Color(0x731C1C22),
                ),
                center = Offset(this.size.width * 0.38f, this.size.height * 0.30f),
                radius = this.size.width * 0.934f, // farthest-corner del CSS
            ),
            radius = radius,
            center = center,
        )

        drawCircle(LabelWhite, radius = radius * 0.39f, center = center)
        drawCircle(RecordBase, radius = radius * 0.073f, center = center)
    }
}
