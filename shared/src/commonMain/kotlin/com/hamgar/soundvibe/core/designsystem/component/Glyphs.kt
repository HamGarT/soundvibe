package com.hamgar.soundvibe.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import kotlin.math.cos
import kotlin.math.sin

/**
 * Icons drawn with [Canvas] instead of pulled from `material-icons-*`.
 *
 * The set the design needs is tiny (a chevron, a sun, transport controls, a bar chart) and
 * every one of them is a few strokes, so drawing them keeps the icon dependency — and the
 * question of which artifact still ships `Icons.Default` on Compose Multiplatform — out of
 * the build entirely. Reach for a real icon library only if this file starts growing.
 */

@Composable
fun ChevronRight(
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    color: Color = SoundvibeColors.TextSecondary,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = w * 0.12f
        // A single ">" — two strokes meeting at the right-hand midpoint.
        drawLine(
            color = color,
            start = Offset(w * 0.35f, h * 0.25f),
            end = Offset(w * 0.65f, h * 0.5f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(w * 0.65f, h * 0.5f),
            end = Offset(w * 0.35f, h * 0.75f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

/** Back affordance in [ScreenHeader]. */
@Composable
fun ChevronLeft(
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    color: Color = Color(0xFFC3C3CD),
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = w * 0.09f
        drawLine(
            color = color,
            start = Offset(w * 0.62f, h * 0.25f),
            end = Offset(w * 0.38f, h * 0.5f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(w * 0.38f, h * 0.5f),
            end = Offset(w * 0.62f, h * 0.75f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

/** Magnifying glass — a circle and a handle at 45°. */
@Composable
fun SearchGlyph(
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
    color: Color = Color(0xFFC3C3CD),
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val stroke = w * 0.077f
        drawCircle(
            color = color,
            radius = w * 0.27f,
            center = Offset(w * 0.458f, w * 0.458f),
            style = Stroke(width = stroke),
        )
        drawLine(
            color = color,
            start = Offset(w * 0.667f, w * 0.667f),
            end = Offset(w * 0.833f, w * 0.833f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

/** The theme-toggle affordance in the top-right of Home. */
@Composable
fun SunGlyph(
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    color: Color = SoundvibeColors.TextSecondary,
    rayCount: Int = 8,
) {
    Canvas(modifier = modifier.size(size)) {
        val radius = this.size.minDimension / 2f
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        val stroke = radius * 0.16f

        drawCircle(
            color = color,
            radius = radius * 0.40f,
            center = center,
            style = Stroke(width = stroke),
        )
        repeat(rayCount) { index ->
            val angle = (index * 360f / rayCount) * (kotlin.math.PI / 180f).toFloat()
            val inner = radius * 0.62f
            val outer = radius * 0.92f
            drawLine(
                color = color,
                start = Offset(center.x + cos(angle) * inner, center.y + sin(angle) * inner),
                end = Offset(center.x + cos(angle) * outer, center.y + sin(angle) * outer),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        }
    }
}

/** Play triangle / pause bars, sized to sit inside a circular transport button. */
@Composable
fun PlayPauseGlyph(
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
    color: Color = SoundvibeColors.TextPrimary,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        if (isPlaying) {
            val barWidth = w * 0.22f
            val gap = w * 0.18f
            val barHeight = h * 0.82f
            val top = (h - barHeight) / 2f
            drawRect(
                color = color,
                topLeft = Offset(w / 2f - gap / 2f - barWidth, top),
                size = Size(barWidth, barHeight),
            )
            drawRect(
                color = color,
                topLeft = Offset(w / 2f + gap / 2f, top),
                size = Size(barWidth, barHeight),
            )
        } else {
            val path = androidx.compose.ui.graphics.Path().apply {
                moveTo(w * 0.28f, h * 0.12f)
                lineTo(w * 0.86f, h * 0.5f)
                lineTo(w * 0.28f, h * 0.88f)
                close()
            }
            drawPath(path, color)
        }
    }
}

/**
 * The three ascending bars on the "Top songs" card. [highlightIndex] is the accent-coloured
 * one — the tallest by default, which is what makes the glyph read as "most played".
 */
@Composable
fun BarChartGlyph(
    modifier: Modifier = Modifier,
    width: Dp = 26.dp,
    height: Dp = 30.dp,
    barFractions: List<Float> = listOf(0.35f, 0.6f, 1.0f),
    highlightIndex: Int = barFractions.lastIndex,
    barColor: Color = SoundvibeColors.TextMuted,
    highlightColor: Color = SoundvibeColors.Accent,
) {
    Canvas(modifier = modifier.size(width = width, height = height)) {
        val count = barFractions.size
        val gap = this.size.width * 0.18f / (count - 1).coerceAtLeast(1)
        val barWidth = (this.size.width - gap * (count - 1)) / count
        barFractions.forEachIndexed { index, fraction ->
            val barHeight = this.size.height * fraction
            drawRect(
                color = if (index == highlightIndex) highlightColor else barColor,
                topLeft = Offset(index * (barWidth + gap), this.size.height - barHeight),
                size = Size(barWidth, barHeight),
            )
        }
    }
}
