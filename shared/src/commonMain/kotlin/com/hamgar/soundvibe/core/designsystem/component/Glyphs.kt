package com.hamgar.soundvibe.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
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

/**
 * A wireframe globe — the online-music affordance next to [SearchGlyph] in Songs' header.
 *
 * Outer circle, equator, one meridian: three strokes that read as "the rest of the world"
 * without importing an icon set for a single glyph. Same line weight as the search glass, so
 * the two sit together as one pair of choices rather than two unrelated icons.
 */
@Composable
fun GlobeGlyph(
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
    color: Color = Color(0xFFC3C3CD),
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val stroke = w * 0.077f
        val center = Offset(w * 0.5f, w * 0.5f)
        val radius = w * 0.36f

        drawCircle(
            color = color,
            radius = radius,
            center = center,
            style = Stroke(width = stroke),
        )
        // The equator, spanning exactly the circle's width at its middle.
        drawLine(
            color = color,
            start = Offset(center.x - radius, center.y),
            end = Offset(center.x + radius, center.y),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        // The meridian, as a narrow oval standing in for the sphere's edge-on longitude.
        val path = Path().apply {
            addOval(
                Rect(
                    left = center.x - w * 0.14f,
                    top = center.y - radius,
                    right = center.x + w * 0.14f,
                    bottom = center.y + radius,
                ),
            )
        }
        drawPath(path = path, color = color, style = Stroke(width = stroke))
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
    rounded: Boolean = false,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        if (isPlaying) {
            val barWidth = w * 0.22f
            val gap = w * 0.18f
            val barHeight = h * 0.82f
            val top = (h - barHeight) / 2f
            val left = Offset(w / 2f - gap / 2f - barWidth, top)
            val right = Offset(w / 2f + gap / 2f, top)
            if (rounded) {
                drawRoundRect(color, topLeft = left, size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(barWidth / 2f))
                drawRoundRect(color, topLeft = right, size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(barWidth / 2f))
            } else {
                drawRect(color, topLeft = left, size = Size(barWidth, barHeight))
                drawRect(color, topLeft = right, size = Size(barWidth, barHeight))
            }
        } else {
            val path = androidx.compose.ui.graphics.Path().apply {
                if (rounded) {
                    val r = w * 0.06f
                    moveTo(w * 0.28f, h * 0.12f + r)
                    lineTo(w * 0.28f, h * 0.88f - r)
                    quadraticTo(w * 0.28f, h * 0.88f, w * 0.28f + r, h * 0.88f - r / 2f)
                    lineTo(w * 0.86f - r, h * 0.5f + r / 2f)
                    quadraticTo(w * 0.86f, h * 0.5f, w * 0.86f - r, h * 0.5f - r / 2f)
                    lineTo(w * 0.28f + r, h * 0.12f + r / 2f)
                    quadraticTo(w * 0.28f, h * 0.12f, w * 0.28f, h * 0.12f + r)
                } else {
                    moveTo(w * 0.28f, h * 0.12f)
                    lineTo(w * 0.86f, h * 0.5f)
                    lineTo(w * 0.28f, h * 0.88f)
                }
                close()
            }
            drawPath(path, color)
        }
    }
}

/**
 * The settings gear on Home.
 *
 * The design's SVG is a single cog outline with eight lobes. Tracing that path exactly buys
 * nothing at 19dp — the lobes resolve to a few pixels each — so this draws the same silhouette
 * as a hub and eight radial teeth, which reads identically at this size and stays legible if
 * it is ever scaled up.
 */

/** A head and shoulders with a plus beside it — "invite someone". */
@Composable
fun PersonAddGlyph(
    modifier: Modifier = Modifier,
    size: Dp = 21.dp,
    color: Color = Color(0xFFC3C3CD),
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val stroke = w * 0.067f
        drawCircle(color, radius = w * 0.142f, center = Offset(w * 0.417f, w * 0.333f), style = Stroke(stroke))
        val shoulders = Path().apply {
            moveTo(w * 0.167f, w * 0.792f)
            lineTo(w * 0.167f, w * 0.729f)
            // A shallow arc would be indistinguishable from a straight line at this size.
            cubicTo(w * 0.167f, w * 0.583f, w * 0.271f, w * 0.583f, w * 0.417f, w * 0.583f)
            cubicTo(w * 0.563f, w * 0.583f, w * 0.667f, w * 0.583f, w * 0.667f, w * 0.729f)
            lineTo(w * 0.667f, w * 0.792f)
        }
        drawPath(shoulders, color, style = Stroke(width = stroke, cap = StrokeCap.Round))
        drawLine(color, Offset(w * 0.792f, w * 0.333f), Offset(w * 0.792f, w * 0.583f), stroke, StrokeCap.Round)
        drawLine(color, Offset(w * 0.667f, w * 0.458f), Offset(w * 0.917f, w * 0.458f), stroke, StrokeCap.Round)
    }
}

/** Three list rules with a plus — "add to playlist". */
@Composable
fun PlaylistAddGlyph(
    modifier: Modifier = Modifier,
    size: Dp = 21.dp,
    color: Color = Color(0xFFC3C3CD),
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val stroke = w * 0.067f
        // The rules shorten down the stack, which is what makes it read as a list.
        listOf(0.292f to 0.625f, 0.5f to 0.625f, 0.708f to 0.375f).forEach { (y, len) ->
            drawLine(
                color,
                Offset(w * 0.167f, w * y),
                Offset(w * (0.167f + len), w * y),
                stroke,
                StrokeCap.Round,
            )
        }
        drawLine(color, Offset(w * 0.75f, w * 0.417f), Offset(w * 0.75f, w * 0.75f), stroke, StrokeCap.Round)
        drawLine(color, Offset(w * 0.583f, w * 0.583f), Offset(w * 0.917f, w * 0.583f), stroke, StrokeCap.Round)
    }
}

/** A waste bin. */
@Composable
fun TrashGlyph(
    modifier: Modifier = Modifier,
    size: Dp = 21.dp,
    color: Color = Color(0xFFD9556A),
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val stroke = w * 0.067f
        drawLine(color, Offset(w * 0.188f, w * 0.292f), Offset(w * 0.813f, w * 0.292f), stroke, StrokeCap.Round)
        val lid = Path().apply {
            moveTo(w * 0.396f, w * 0.292f)
            lineTo(w * 0.396f, w * 0.2f)
            lineTo(w * 0.604f, w * 0.2f)
            lineTo(w * 0.604f, w * 0.292f)
        }
        drawPath(lid, color, style = Stroke(width = stroke, cap = StrokeCap.Round))
        val body = Path().apply {
            moveTo(w * 0.271f, w * 0.292f)
            lineTo(w * 0.313f, w * 0.842f)
            lineTo(w * 0.688f, w * 0.842f)
            lineTo(w * 0.729f, w * 0.292f)
        }
        drawPath(body, color, style = Stroke(width = stroke, cap = StrokeCap.Round))
        listOf(0.438f, 0.563f).forEach { x ->
            drawLine(color, Offset(w * x, w * 0.438f), Offset(w * x, w * 0.667f), stroke, StrokeCap.Round)
        }
    }
}

/** A pencil on a baseline — "edit this track's tags". */
@Composable
fun EditGlyph(
    modifier: Modifier = Modifier,
    size: Dp = 21.dp,
    color: Color = Color(0xFFC3C3CD),
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val stroke = w * 0.067f
        // The nib and the barrel as one outline, drawn as a slanted rectangle running from the
        // bottom-left up to the top-right.
        val body = Path().apply {
            moveTo(w * 0.208f, w * 0.792f)
            lineTo(w * 0.313f, w * 0.75f)
            lineTo(w * 0.792f, w * 0.271f)
            lineTo(w * 0.688f, w * 0.167f)
            lineTo(w * 0.208f, w * 0.646f)
            close()
        }
        drawPath(body, color, style = Stroke(width = stroke, cap = StrokeCap.Round))
        // The ferrule: the short cross-stroke that stops it reading as a plain arrow.
        drawLine(
            color,
            Offset(w * 0.583f, w * 0.271f),
            Offset(w * 0.688f, w * 0.375f),
            stroke,
            StrokeCap.Round,
        )
    }
}

/** A circled "i". */
@Composable
fun InfoGlyph(
    modifier: Modifier = Modifier,
    size: Dp = 21.dp,
    color: Color = Color(0xFFC3C3CD),
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val stroke = w * 0.067f
        drawCircle(color, radius = w * 0.354f, center = Offset(w / 2f, w / 2f), style = Stroke(stroke))
        drawLine(color, Offset(w / 2f, w * 0.458f), Offset(w / 2f, w * 0.667f), stroke, StrokeCap.Round)
        // The dot, drawn as a zero-length round-capped line so it matches the stroke exactly.
        drawLine(color, Offset(w / 2f, w * 0.333f), Offset(w / 2f, w * 0.333f), stroke, StrokeCap.Round)
    }
}

/** A cross, for dismiss and delete. */
@Composable
fun CloseGlyph(
    modifier: Modifier = Modifier,
    size: Dp = 17.dp,
    color: Color = Color(0xFFC3C3CD),
    strokeWidth: Float = 0.112f,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val stroke = w * strokeWidth
        drawLine(color, Offset(w * 0.25f, w * 0.25f), Offset(w * 0.75f, w * 0.75f), stroke, StrokeCap.Round)
        drawLine(color, Offset(w * 0.75f, w * 0.25f), Offset(w * 0.25f, w * 0.75f), stroke, StrokeCap.Round)
    }
}

/** A tick, for confirm and save. */
@Composable
fun CheckGlyph(
    modifier: Modifier = Modifier,
    size: Dp = 17.dp,
    color: Color = Color(0xFF0F0F13),
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val stroke = w * 0.14f
        val path = Path().apply {
            moveTo(w * 0.21f, w * 0.52f)
            lineTo(w * 0.40f, w * 0.71f)
            lineTo(w * 0.79f, w * 0.29f)
        }
        drawPath(path, color, style = Stroke(width = stroke, cap = StrokeCap.Round))
    }
}

/** A stopwatch — the per-line "stamp this at the current position" button. */
@Composable
fun ClockGlyph(
    modifier: Modifier = Modifier,
    size: Dp = 15.dp,
    color: Color = SoundvibeColors.TextSecondary,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val stroke = w * 0.071f
        val center = Offset(w * 0.5f, w * 0.542f)
        drawCircle(color, radius = w * 0.292f, center = center, style = Stroke(width = stroke))
        // Hands, at roughly ten past.
        drawLine(color, center, Offset(center.x, center.y - w * 0.146f), stroke, StrokeCap.Round)
        drawLine(color, center, Offset(center.x + w * 0.083f, center.y + w * 0.062f), stroke, StrokeCap.Round)
        // The crown across the top, which is what separates a stopwatch from a clock face.
        drawLine(
            color,
            Offset(w * 0.417f, w * 0.125f),
            Offset(w * 0.583f, w * 0.125f),
            stroke,
            StrokeCap.Round,
        )
    }
}

/** Collapse affordance in the Now Playing header — a wide, shallow "v". */
@Composable
fun ChevronDown(
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    color: Color = Color(0xFFC3C3CD),
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = w * 0.071f
        drawLine(
            color = color,
            start = Offset(w * 0.25f, h * 0.417f),
            end = Offset(w * 0.5f, h * 0.625f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(w * 0.5f, h * 0.625f),
            end = Offset(w * 0.75f, h * 0.417f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

/** Share / open-out — a box with a corner missing and an arrow escaping through it. */
@Composable
fun ShareGlyph(
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
    color: Color = Color(0xFFC3C3CD),
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val stroke = w * 0.077f
        // The open box: down the left, along the bottom, part-way up the right.
        val box = Path().apply {
            moveTo(w * 0.333f, w * 0.208f)
            lineTo(w * 0.208f, w * 0.208f)
            lineTo(w * 0.208f, w * 0.792f)
            lineTo(w * 0.792f, w * 0.792f)
            lineTo(w * 0.792f, w * 0.667f)
        }
        drawPath(box, color, style = Stroke(width = stroke, cap = StrokeCap.Round))

        // Arrowhead in the top-right corner, plus the diagonal shooting out of the box.
        val head = Path().apply {
            moveTo(w * 0.583f, w * 0.167f)
            lineTo(w * 0.833f, w * 0.167f)
            lineTo(w * 0.833f, w * 0.417f)
        }
        drawPath(head, color, style = Stroke(width = stroke, cap = StrokeCap.Round))
        drawLine(
            color = color,
            start = Offset(w * 0.833f, w * 0.167f),
            end = Offset(w * 0.5f, w * 0.5f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

/**
 * The like affordance. [filled] paints the heart solid as well as stroking it, which is what
 * separates the liked state from the unliked one at this size — a colour change alone reads
 * as ambiguous against the dark plinth.
 */
@Composable
fun HeartGlyph(
    filled: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
    color: Color = SoundvibeColors.TextSecondary,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        // Two lobes meeting at a point, traced as cubics — the same silhouette as the
        // design's `M12 20s-7-4.5-7-9.2A4 4 0 0 1 12 8a4 4 0 0 1 7 2.8C19 15.5 12 20 12 20z`.
        val heart = Path().apply {
            moveTo(w * 0.5f, h * 0.833f)
            cubicTo(w * 0.21f, h * 0.65f, w * 0.208f, h * 0.52f, w * 0.208f, h * 0.45f)
            cubicTo(w * 0.208f, h * 0.24f, w * 0.42f, h * 0.24f, w * 0.5f, h * 0.375f)
            cubicTo(w * 0.58f, h * 0.24f, w * 0.792f, h * 0.24f, w * 0.792f, h * 0.45f)
            cubicTo(w * 0.792f, h * 0.52f, w * 0.79f, h * 0.65f, w * 0.5f, h * 0.833f)
            close()
        }
        if (filled) drawPath(heart, color)
        drawPath(heart, color, style = Stroke(width = w * 0.057f))
    }
}

/** Spatial-audio mark: a dot inside two pairs of widening arcs. */
@Composable
fun SpatialAudioGlyph(
    modifier: Modifier = Modifier,
    size: Dp = 23.dp,
    color: Color = SoundvibeColors.TextSecondary,
) {
    Canvas(modifier = modifier.size(size)) {
        val d = this.size.minDimension
        val stroke = d * 0.067f
        val center = Offset(d / 2f, d / 2f)

        drawCircle(color = color, radius = d * 0.1f, center = center)

        // Each pair is one arc mirrored about the vertical axis, so only the sweep differs.
        listOf(d * 0.146f to 100f, d * 0.258f to 120f).forEach { (inset, sweep) ->
            val box = Size(inset * 2f, inset * 2f)
            val topLeft = Offset(center.x - inset, center.y - inset)
            drawArc(
                color = color,
                startAngle = 180f - sweep / 2f,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = topLeft,
                size = box,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
            drawArc(
                color = color,
                startAngle = -sweep / 2f,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = topLeft,
                size = box,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
        }
    }
}

/**
 * The equaliser mark — five bars of uneven height, bottom-aligned. Distinct from
 * [BarChartGlyph], which ascends monotonically and carries an accent bar; this one is
 * deliberately jagged so it reads as levels rather than a ranking.
 *
 * Only one bar reaches the top while every one of them reaches the floor, so the mark's weight
 * sits well below the middle of its box even though its outline fills it — about an eighth of
 * the height, which beside a centred mark reads as this one having slipped down the row. The
 * bars are drawn into [BAR_BAND] of the height, resting on a floor that much above the bottom
 * edge, which lifts the weight back towards the centre without touching what makes the mark
 * legible: the bars still share a baseline, and the jagged tops are untouched.
 */
@Composable
fun EqualizerGlyph(
    modifier: Modifier = Modifier,
    width: Dp = 18.dp,
    height: Dp = 19.dp,
    color: Color = SoundvibeColors.TextSecondary,
    barFractions: List<Float> = listOf(0.474f, 0.895f, 0.632f, 1.0f, 0.421f),
) {
    Canvas(modifier = modifier.size(width = width, height = height)) {
        val count = barFractions.size
        val gap = this.size.width * 0.1f / (count - 1).coerceAtLeast(1)
        val barWidth = (this.size.width - gap * (count - 1)) / count
        val radius = CornerRadius(barWidth / 2f)
        val band = this.size.height * BAR_BAND
        barFractions.forEachIndexed { index, fraction ->
            val barHeight = band * fraction
            drawRoundRect(
                color = color,
                topLeft = Offset(index * (barWidth + gap), band - barHeight),
                size = Size(barWidth, barHeight),
                cornerRadius = radius,
            )
        }
    }
}

/** How much of [EqualizerGlyph]'s box the bars occupy; the rest is the gap under the floor. */
private const val BAR_BAND = 0.9f

/**
 * Playback-rate mark: a speedometer dial with a needle pointing up-right.
 *
 * A half dial has no ink below its own baseline, so drawing it about the centre of the box
 * leaves everything it *does* draw in the top half — measured, its ink ran from 0.11 to 0.60 of
 * the height, centred a seventh of the box high. Beside marks that are centred in theirs (the
 * overflow dots, the spatial arcs) that read as this one sitting up out of the row, which is
 * exactly how it looked in the player's utility row.
 *
 * So the dial hangs from [OPTICAL_DROP] below centre and the ink lands centred instead. The
 * correction is here rather than in the row because it is a property of the drawing: any caller
 * putting this beside another glyph would otherwise have to rediscover it.
 */
@Composable
fun SpeedGlyph(
    modifier: Modifier = Modifier,
    size: Dp = 21.dp,
    color: Color = SoundvibeColors.TextSecondary,
) {
    Canvas(modifier = modifier.size(size)) {
        val d = this.size.minDimension
        val stroke = d * 0.076f
        val inset = d * 0.146f
        val drop = d * OPTICAL_DROP
        drawArc(
            color = color,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(inset, inset + drop),
            size = Size(d - inset * 2f, d - inset * 2f),
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
        drawLine(
            color = color,
            start = Offset(d * 0.5f, d * 0.563f + drop),
            end = Offset(d * 0.667f, d * 0.375f + drop),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

/** How far [SpeedGlyph] hangs below the centre of its box — half the height of its own ink. */
private const val OPTICAL_DROP = 0.146f

/** Overflow affordance — three dots stacked vertically. */
@Composable
fun MoreGlyph(
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    color: Color = SoundvibeColors.TextSecondary,
) {
    Canvas(modifier = modifier.size(size)) {
        val d = this.size.minDimension
        val radius = d * 0.085f
        listOf(0.25f, 0.5f, 0.75f).forEach { fraction ->
            drawCircle(color = color, radius = radius, center = Offset(d / 2f, d * fraction))
        }
    }
}

/** Repeat: two opposed arrows, drawn as the design's flat zig-zag rather than a loop. */
@Composable
fun RepeatGlyph(
    modifier: Modifier = Modifier,
    size: Dp = 26.dp,
    color: Color = SoundvibeColors.TextPrimary,
) {
    Canvas(modifier = modifier.size(size)) {
        val d = this.size.minDimension
        val stroke = d * 0.071f
        val top = Path().apply {
            moveTo(d * 0.167f, d * 0.375f)
            lineTo(d * 0.708f, d * 0.375f)
            lineTo(d * 0.583f, d * 0.25f)
        }
        val bottom = Path().apply {
            moveTo(d * 0.833f, d * 0.625f)
            lineTo(d * 0.292f, d * 0.625f)
            lineTo(d * 0.417f, d * 0.75f)
        }
        listOf(top, bottom).forEach {
            drawPath(it, color, style = Stroke(width = stroke, cap = StrokeCap.Round))
        }
    }
}

/**
 * Skip-track: a filled triangle against a bar. [forward] points the triangle right and puts
 * the bar on the trailing edge; false mirrors both.
 */
@Composable
fun SkipGlyph(
    forward: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 21.dp,
    color: Color = SoundvibeColors.TextPrimary,
    rounded: Boolean = false,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val barWidth = w * 0.15f
        val gap = w * 0.1f
        val triWidth = w - barWidth - gap
        val barHeight = h * 0.9f
        val top = (h - barHeight) / 2f

        // Skip-forward puts the triangle first and the bar against the trailing edge;
        // skip-back is the same shapes with their x-extents swapped.
        val barX = if (forward) w - barWidth else 0f
        val triStart = if (forward) 0f else w
        val triTip = if (forward) triWidth else w - triWidth

        drawRoundRect(
            color = color,
            topLeft = Offset(barX, top),
            size = Size(barWidth, barHeight),
            cornerRadius = CornerRadius(barWidth / 2f),
        )
        val triangle = Path().apply {
            if (rounded) {
                val r = w * 0.06f
                val direction = if (forward) 1f else -1f
                moveTo(triStart, top + r)
                lineTo(triStart, top + barHeight - r)
                quadraticTo(triStart, top + barHeight,
                    triStart + direction * r, top + barHeight - r / 2f)
                lineTo(triTip - direction * r, h / 2f + r / 2f)
                quadraticTo(triTip, h / 2f,
                    triTip - direction * r, h / 2f - r / 2f)
                lineTo(triStart + direction * r, top + r / 2f)
                quadraticTo(triStart, top, triStart, top + r)
            } else {
                moveTo(triStart, top)
                lineTo(triTip, h / 2f)
                lineTo(triStart, top + barHeight)
            }
            close()
        }
        drawPath(triangle, color)
    }
}

/** Queue: three left-aligned bars, the last one short. */
@Composable
fun QueueGlyph(
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
    color: Color = SoundvibeColors.TextPrimary,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val bar = h * 0.109f
        val gap = (h - bar * 3f) / 2f
        listOf(1f, 1f, 0.591f).forEachIndexed { index, fraction ->
            drawRoundRect(
                color = color,
                topLeft = Offset(0f, index * (bar + gap)),
                size = Size(w * fraction, bar),
                cornerRadius = CornerRadius(bar / 2f),
            )
        }
    }
}

/**
 * The three ascending bars on the "Top songs" row. [highlightIndex] is the accent-coloured
 * one — the tallest by default, which is what makes the glyph read as "most played".
 *
 * [barColors] overrides the flat [barColor] per bar, so the unhighlighted bars can fade in
 * toward the accent one instead of sitting at one weight; the design uses that ramp on Home.
 * Indices past its end fall back to [barColor], so a short list is not an error.
 */
@Composable
fun BarChartGlyph(
    modifier: Modifier = Modifier,
    width: Dp = 26.dp,
    height: Dp = 30.dp,
    barFractions: List<Float> = listOf(0.35f, 0.6f, 1.0f),
    highlightIndex: Int = barFractions.lastIndex,
    barColor: Color = SoundvibeColors.TextMuted,
    barColors: List<Color> = emptyList(),
    highlightColor: Color = SoundvibeColors.Accent,
) {
    Canvas(modifier = modifier.size(width = width, height = height)) {
        val count = barFractions.size
        val gap = this.size.width * 0.18f / (count - 1).coerceAtLeast(1)
        val barWidth = (this.size.width - gap * (count - 1)) / count
        barFractions.forEachIndexed { index, fraction ->
            val barHeight = this.size.height * fraction
            drawRect(
                color = when {
                    index == highlightIndex -> highlightColor
                    else -> barColors.getOrElse(index) { barColor }
                },
                topLeft = Offset(index * (barWidth + gap), this.size.height - barHeight),
                size = Size(barWidth, barHeight),
            )
        }
    }
}

/**
 * The "opens something" mark on Home's summary rows — an arrow leaving through the top-right,
 * `M7 17L17 7` with the `M8 7h9v9` head, at the design's proportions.
 *
 * Distinct from [ChevronRight], which means "next in a sequence". This one is used where the
 * whole row is a door into another screen.
 */
@Composable
fun ArrowUpRightGlyph(
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
    color: Color = SoundvibeColors.TextSecondary,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val stroke = w * 0.075f
        drawLine(
            color = color,
            start = Offset(w * 0.292f, w * 0.708f),
            end = Offset(w * 0.708f, w * 0.292f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        // The head, drawn as the corner bracket the design uses rather than as a filled
        // triangle — it keeps the same stroke weight as the shaft at every size.
        val head = Path().apply {
            moveTo(w * 0.333f, w * 0.292f)
            lineTo(w * 0.708f, w * 0.292f)
            lineTo(w * 0.708f, w * 0.667f)
        }
        drawPath(head, color, style = Stroke(width = stroke, cap = StrokeCap.Round))
    }
}

/** A plus — "add", wherever something new can be made or attached. */
@Composable
fun PlusGlyph(
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    color: Color = SoundvibeColors.Accent,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val stroke = w * 0.09f
        drawLine(color, Offset(w / 2f, w * 0.25f), Offset(w / 2f, w * 0.75f), stroke, StrokeCap.Round)
        drawLine(color, Offset(w * 0.25f, w / 2f), Offset(w * 0.75f, w / 2f), stroke, StrokeCap.Round)
    }
}

/**
 * Shuffle: two paths crossing, each ending in a corner-bracket arrowhead on the right.
 *
 * The long diagonal runs corner to corner while the short one only covers the lower right,
 * with a stub at the upper left — that asymmetry is what reads as two routes crossing rather
 * than as an X. Bracket heads rather than filled triangles, matching [ArrowUpRightGlyph].
 */
@Composable
fun ShuffleGlyph(
    modifier: Modifier = Modifier,
    size: Dp = 19.dp,
    color: Color = SoundvibeColors.TextPrimary,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val stroke = w * 0.075f
        val line = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)

        // The design's viewBox is 24 wide, so every literal below is its coordinate / 24.
        fun path(build: Path.() -> Unit) = Path().apply(build)

        // M4 20 L21 3 — the full diagonal.
        drawLine(
            color = color,
            start = Offset(w * 0.167f, w * 0.833f),
            end = Offset(w * 0.875f, w * 0.125f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        // M4 4 l5 5 — the second route's stub, entering from the left.
        drawLine(
            color = color,
            start = Offset(w * 0.167f, w * 0.167f),
            end = Offset(w * 0.375f, w * 0.375f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        // M15 15 l6 6 — and where it leaves, bottom right.
        drawLine(
            color = color,
            start = Offset(w * 0.625f, w * 0.625f),
            end = Offset(w * 0.875f, w * 0.875f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        // M16 3 h5 v5 — the upper head.
        drawPath(
            path {
                moveTo(w * 0.667f, w * 0.125f)
                lineTo(w * 0.875f, w * 0.125f)
                lineTo(w * 0.875f, w * 0.333f)
            },
            color,
            style = line,
        )
        // M21 16 v5 h-5 — the lower head.
        drawPath(
            path {
                moveTo(w * 0.875f, w * 0.667f)
                lineTo(w * 0.875f, w * 0.875f)
                lineTo(w * 0.667f, w * 0.875f)
            },
            color,
            style = line,
        )
    }
}

/**
 * A diagonal arrow pointing out of the top-right corner — "this opens".
 *
 * Drawn rather than reusing [ChevronRight] rotated: the shaft is what carries the meaning
 * here. A chevron says "there is more this way" and belongs in a row; this says "leave the
 * page", and it sits in the corner of a tile that is itself the link.
 */
@Composable
fun ArrowUpRight(
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
    color: Color = Color(0xFFC3C3CD),
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val stroke = w * 0.11f
        // The shaft, corner to corner.
        drawLine(
            color = color,
            start = Offset(w * 0.24f, w * 0.76f),
            end = Offset(w * 0.76f, w * 0.24f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        // The head: two arms back from the tip, not a closed triangle — at 18dp a filled head
        // turns into a blob.
        drawLine(
            color = color,
            start = Offset(w * 0.36f, w * 0.24f),
            end = Offset(w * 0.76f, w * 0.24f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(w * 0.76f, w * 0.24f),
            end = Offset(w * 0.76f, w * 0.64f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

/** A pencil on a diagonal — "rename". */
@Composable
fun PencilGlyph(
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    color: Color = Color(0xFFC3C3CD),
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val stroke = w * 0.095f
        // The body, tip at bottom-left and butt at top-right.
        drawLine(
            color = color,
            start = Offset(w * 0.26f, w * 0.74f),
            end = Offset(w * 0.70f, w * 0.30f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        // The ferrule: a short second stroke parallel to the body, which is what reads as a
        // pencil rather than as a plain diagonal line at this size.
        drawLine(
            color = color,
            start = Offset(w * 0.62f, w * 0.22f),
            end = Offset(w * 0.78f, w * 0.38f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        // The line being written on.
        drawLine(
            color = color,
            start = Offset(w * 0.22f, w * 0.82f),
            end = Offset(w * 0.80f, w * 0.82f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

/**
 * A circular arrow — the reload mark inside the pull-to-refresh indicator.
 *
 * An open ring rather than a closed one, with a solid head on the leading end: at 20dp a ring
 * that closes reads as a letter O, and the whole job of this glyph is to say "again".
 *
 * The gap sits at the top, where the head is, so a rotating copy of it looks like it is chasing
 * its own tail rather than wobbling.
 */
@Composable
fun RefreshGlyph(
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    color: Color = SoundvibeColors.TextPrimary,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val stroke = w * 0.1f
        val radius = w * 0.32f
        val center = Offset(w * 0.5f, w * 0.5f)

        // 290° of arc, opening at the top right where the arrowhead lands.
        drawArc(
            color = color,
            startAngle = -50f,
            sweepAngle = 290f,
            useCenter = false,
            topLeft = Offset(center.x - radius, center.y - radius),
            size = Size(radius * 2, radius * 2),
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )

        // The head, as a triangle on the tangent at the arc's open end.
        val headAngle = (-50f) * (kotlin.math.PI.toFloat() / 180f)
        val tip = Offset(
            center.x + radius * cos(headAngle),
            center.y + radius * sin(headAngle),
        )
        val head = w * 0.2f
        val path = Path().apply {
            moveTo(tip.x + head * 0.5f, tip.y - head * 0.35f)
            lineTo(tip.x - head * 0.5f, tip.y - head * 0.5f)
            lineTo(tip.x + head * 0.1f, tip.y + head * 0.6f)
            close()
        }
        drawPath(path = path, color = color)
    }
}

/**
 * An eye, struck through when [hidden] — the reveal control on a password field.
 *
 * One glyph for both states rather than two, because the shape has to read as the same
 * object gaining and losing a stroke: two icons that merely look alike would flicker into
 * each other on every tap. The slash is drawn last so it crosses the pupil.
 *
 * @param hidden whether the password is currently masked, which is what the slash means: the
 *   glyph shows the *state*, not the action the tap would take.
 */
@Composable
fun EyeGlyph(
    hidden: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    color: Color = SoundvibeColors.TextSecondary,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val stroke = w * 0.09f
        // The almond: two arcs mirrored about the midline, meeting at the corners.
        val outline = Path().apply {
            moveTo(w * 0.08f, w * 0.5f)
            quadraticTo(w * 0.5f, w * 0.16f, w * 0.92f, w * 0.5f)
            quadraticTo(w * 0.5f, w * 0.84f, w * 0.08f, w * 0.5f)
            close()
        }
        drawPath(outline, color, style = Stroke(width = stroke, join = StrokeJoin.Round))
        drawCircle(color, radius = w * 0.14f, center = Offset(w * 0.5f, w * 0.5f))

        if (hidden) {
            drawLine(
                color = color,
                start = Offset(w * 0.2f, w * 0.2f),
                end = Offset(w * 0.8f, w * 0.8f),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        }
    }
}

/**
 * A framed picture — the "replace this track's cover" action.
 *
 * Reads as artwork rather than as a photograph: a square frame with a horizon and a sun in
 * it, which at 21dp is the most a picture can say. A camera would have meant taking one.
 */
@Composable
fun ImageGlyph(
    modifier: Modifier = Modifier,
    size: Dp = 21.dp,
    color: Color = SoundvibeColors.TextSecondary,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val stroke = w * 0.085f
        val inset = w * 0.14f
        drawRoundRect(
            color = color,
            topLeft = Offset(inset, inset),
            size = Size(w - inset * 2, w - inset * 2),
            cornerRadius = CornerRadius(w * 0.12f, w * 0.12f),
            style = Stroke(width = stroke),
        )
        // The sun, high on the left, kept clear of the frame's corner radius.
        drawCircle(color, radius = w * 0.07f, center = Offset(w * 0.36f, w * 0.36f))
        // The horizon: a ridge rising from the left edge of the frame to its right one, so it
        // reads as a landscape inside the frame rather than as a stray stroke across it.
        val ridge = Path().apply {
            moveTo(inset, w * 0.68f)
            lineTo(w * 0.42f, w * 0.44f)
            lineTo(w - inset, w * 0.68f)
        }
        drawPath(ridge, color, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/**
 * Rows with their leading squares — the shelf's list layout.
 *
 * Drawn as three thumbnails with a line of text beside each rather than as three bare rules,
 * because the thing it switches to is a list *of covers*: bare rules would read as a
 * hamburger menu, which is a different promise entirely.
 */
@Composable
fun ListViewGlyph(
    modifier: Modifier = Modifier,
    size: Dp = 21.dp,
    color: Color = SoundvibeColors.TextSecondary,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val block = w * 0.2f
        val gap = (w - block * 3) / 2f
        repeat(3) { row ->
            val top = row * (block + gap)
            drawRoundRect(
                color = color,
                topLeft = Offset(0f, top),
                size = Size(block, block),
                cornerRadius = CornerRadius(w * 0.03f, w * 0.03f),
            )
            // The text beside it, as one rule on the row's optical centre. Two would be truer
            // to the row it stands for and unreadable at this size.
            drawLine(
                color = color,
                start = Offset(block + w * 0.14f, top + block / 2f),
                end = Offset(w, top + block / 2f),
                strokeWidth = block * 0.42f,
                cap = StrokeCap.Round,
            )
        }
    }
}

/** Four tiles — the shelf's grid layout, and the counterpart to [ListViewGlyph]. */
@Composable
fun GridViewGlyph(
    modifier: Modifier = Modifier,
    size: Dp = 21.dp,
    color: Color = SoundvibeColors.TextSecondary,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val gap = w * 0.16f
        val cell = (w - gap) / 2f
        for (row in 0..1) {
            for (column in 0..1) {
                drawRoundRect(
                    color = color,
                    topLeft = Offset(column * (cell + gap), row * (cell + gap)),
                    size = Size(cell, cell),
                    cornerRadius = CornerRadius(w * 0.06f, w * 0.06f),
                )
            }
        }
    }
}

/**
 * Two sliders — the shelf's display options.
 *
 * A pair of tracks with a knob on each, offset from one another so the shape reads as
 * "settings for what is on screen" rather than as a menu. Deliberately not a cogwheel: a cog
 * in a screen's own header promises app settings, and this opens a sheet about this shelf.
 */
@Composable
fun TuneGlyph(
    modifier: Modifier = Modifier,
    size: Dp = 21.dp,
    color: Color = SoundvibeColors.TextSecondary,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val stroke = w * 0.085f
        val knob = w * 0.13f
        // Two tracks at the thirds, each with its knob on the opposite side, so neither the
        // lines nor the knobs line up into a single vertical.
        listOf(w * 0.33f to w * 0.63f, w * 0.67f to w * 0.37f).forEach { (y, knobX) ->
            // The track is drawn in two pieces with the knob in the gap, rather than as one
            // line with a disc over it: a filled dot on a line of its own colour is a blob,
            // and punching the gap with the page colour would assume what is behind this.
            val clearance = knob + stroke
            drawLine(
                color = color,
                start = Offset(0f, y),
                end = Offset(knobX - clearance, y),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = color,
                start = Offset(knobX + clearance, y),
                end = Offset(w, y),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
            drawCircle(color, radius = knob, center = Offset(knobX, y), style = Stroke(stroke))
        }
    }
}

/** An arrow dropping into a tray — "download this track". */
@Composable
fun DownloadGlyph(
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    color: Color = SoundvibeColors.TextSecondary,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val stroke = w * 0.09f
        // The shaft, stopping at the arrowhead so the two meet once rather than stacking.
        drawLine(
            color = color,
            start = Offset(w * 0.5f, w * 0.18f),
            end = Offset(w * 0.5f, w * 0.54f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        // The head: two arms back up from the shaft's foot.
        val head = Path().apply {
            moveTo(w * 0.32f, w * 0.42f)
            lineTo(w * 0.5f, w * 0.62f)
            lineTo(w * 0.68f, w * 0.42f)
        }
        drawPath(head, color, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
        // The tray it lands in, the head just touching its lip.
        drawLine(
            color = color,
            start = Offset(w * 0.2f, w * 0.83f),
            end = Offset(w * 0.8f, w * 0.83f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

/**
 * Two people — the "artists" of a track.
 *
 * The same head-and-shoulders silhouette as [PersonAddGlyph], twice: a smaller figure behind
 * and right, a larger one in front and left, so the pair reads as a group rather than as the
 * add affordance.
 */
@Composable
fun PeopleGlyph(
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    color: Color = SoundvibeColors.TextSecondary,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val stroke = w * 0.06f

        // The rear figure, drawn first so the front one overlaps it.
        drawCircle(
            color = color,
            radius = w * 0.115f,
            center = Offset(w * 0.68f, w * 0.3f),
            style = Stroke(width = stroke),
        )
        val rear = Path().apply {
            moveTo(w * 0.49f, w * 0.85f)
            cubicTo(w * 0.49f, w * 0.63f, w * 0.585f, w * 0.63f, w * 0.68f, w * 0.63f)
            cubicTo(w * 0.775f, w * 0.63f, w * 0.87f, w * 0.63f, w * 0.87f, w * 0.76f)
            lineTo(w * 0.87f, w * 0.85f)
        }
        drawPath(rear, color, style = Stroke(width = stroke, cap = StrokeCap.Round))

        drawCircle(
            color = color,
            radius = w * 0.13f,
            center = Offset(w * 0.34f, w * 0.31f),
            style = Stroke(width = stroke),
        )
        val front = Path().apply {
            moveTo(w * 0.12f, w * 0.85f)
            cubicTo(w * 0.12f, w * 0.61f, w * 0.235f, w * 0.61f, w * 0.34f, w * 0.61f)
            cubicTo(w * 0.445f, w * 0.61f, w * 0.56f, w * 0.61f, w * 0.56f, w * 0.74f)
            lineTo(w * 0.56f, w * 0.85f)
        }
        drawPath(front, color, style = Stroke(width = stroke, cap = StrokeCap.Round))
    }
}

/** A disc — the "this song has an album" mark. Two rings, the inner one the label hole. */
@Composable
fun AlbumGlyph(
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    color: Color = SoundvibeColors.TextSecondary,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val stroke = w * 0.08f
        val center = Offset(w * 0.5f, w * 0.5f)
        drawCircle(color, radius = w * 0.33f, center = center, style = Stroke(width = stroke))
        drawCircle(color, radius = w * 0.08f, center = center, style = Stroke(width = stroke))
    }
}

/**
 * A broadcast marking — "start radio".
 *
 * A dot with arcs radiating off it to the upper right: a horn, rather than the widening rings
 * of [SpatialAudioGlyph], so the two marks never read as the same action. The arcs share the
 * dot's centre and shrink their sweep as they grow, which is what gives the horn its shape.
 */
@Composable
fun RadioGlyph(
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    color: Color = SoundvibeColors.TextSecondary,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val stroke = w * 0.08f
        val center = Offset(w * 0.42f, w * 0.55f)
        drawCircle(color, radius = w * 0.12f, center = center, style = Stroke(width = stroke))
        listOf(
            w * 0.2f to 85f,
            w * 0.3f to 70f,
            w * 0.4f to 55f,
        ).forEach { (radius, sweep) ->
            drawArc(
                color = color,
                startAngle = -42.5f,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = Offset(center.x - radius, center.y - radius),
                size = Size(radius * 2f, radius * 2f),
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
        }
    }
}

/**
 * A single note — the whole-library mark.
 *
 * The stem-and-flag stroke the bottom bar used for its Songs tab, drawn here so the Library's
 * own shelf can name itself without borrowing a mark that moved.
 */
@Composable
fun NoteGlyph(
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    color: Color = SoundvibeColors.TextSecondary,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = Stroke(width = w * 0.07f, cap = StrokeCap.Round, join = StrokeJoin.Round)

        // Stem and flag, angled like the bar's own note.
        drawLine(
            color = color,
            start = Offset(w * 0.40f, h * 0.82f),
            end = Offset(w * 0.40f, h * 0.20f),
            strokeWidth = stroke.width,
            cap = StrokeCap.Round,
        )
        drawPath(
            Path().apply {
                moveTo(w * 0.40f, h * 0.20f)
                lineTo(w * 0.78f, h * 0.30f)
                lineTo(w * 0.78f, h * 0.45f)
                lineTo(w * 0.40f, h * 0.37f)
            },
            color = color,
            style = stroke,
        )
        // The head, sitting on the same baseline as the stem's base.
        drawCircle(
            color = color,
            radius = w * 0.22f,
            center = Offset(w * 0.40f, h * 0.82f),
            style = stroke,
        )
    }
}
