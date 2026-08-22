package com.hamgar.soundvibe.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * What a tile does to cover art so the art belongs to the design and the type can sit on it.
 *
 * Shared rather than copied per screen: Home's crates row and the Crates shelf run the same
 * idea at different sizes, and two implementations of it would drift.
 *
 * This was a duotone first — the tile's colour blended into the picture with
 * `BlendMode.Color`, which takes hue and saturation from the colour and light and shade from
 * the photograph. It worked, and it was wrong: every fill in this palette is the accent's own
 * hue at some fraction of its chroma, so putting all of them through a blend that keeps only
 * hue turned every tile on the shelf the same colour. The photographs stopped telling one
 * crate from another, which is the one thing they were there to do.
 *
 * A gradient keeps both. The picture is left alone where it is a picture, and the colour is
 * painted where the type goes — as itself, at its own lightness.
 *
 * Which colour that is, is the palette's business rather than this file's: a tile hands in the
 * member of the accent's family it wears, and the tints the flat tiles use are deliberately
 * not it. See `accentVariants` in the theme for why pulling those toward the accent instead
 * only made five colours into one.
 */

/**
 * Where the colour starts to come up, as a fraction of the tile's height.
 *
 * Everything above this is the sleeve, untouched. Lower it and the tile becomes a colour with
 * a picture at the top; raise it and the colour turns back into a caption bar.
 */
const val GradientStart = 0.0f

/** How solid the colour is by the bottom edge, where the name sits. */
const val GradientBottomAlpha = 1f

/**
 * How hard the ramp leans into the lower half.
 *
 * A straight run from [GradientStart] to the bottom edge is only half opaque at half height,
 * which reads as a wash rather than as colour. Below 1f the curve gets there earlier — the
 * picture still comes through where it is a picture, and the bottom is properly the tile's
 * colour. Above 1f it holds off and the colour stays a caption bar.
 */
private const val GradientBias = 0.45f

/**
 * How many stops the curve is drawn with.
 *
 * A gradient in Compose is straight between one stop and the next, so a curve described by
 * three of them is three straight runs — and the eye finds every place the slope changes.
 * These are cheap: a dozen colours worked out once per tile, and the seams disappear.
 */
private const val GradientStops = 14
private const val TopStops = 5

/**
 * A breath of the same colour along the top edge.
 *
 * The track count sits up there over whatever the sleeve happens to be, and a bright one
 * swallows it. Kept in the tile's colour rather than in black, so the tile still reads as one
 * piece rather than as a picture with two grey bands on it.
 */
const val GradientTopAlpha = 0.35f

/**
 * The tile's colour, painted up from the bottom edge into the picture.
 *
 * [alpha] is the tile's weight in the mix — how much colour it ends on. The shelf's quieter
 * fills use it to stay quiet without giving up the shape: a faint tile is the same gradient,
 * shorter and thinner, not a different treatment.
 */
fun Modifier.coverGradient(colour: Color, alpha: Float = GradientBottomAlpha): Modifier {
    val stops = buildList {
        // The breath along the top edge, easing away to nothing by the time the sleeve
        // starts. Skipped when the rise begins at the edge itself: there is no room for it,
        // and laying several stops on the same position is a gradient of nothing.
        if (GradientStart > 0f) {
            for (i in 0..TopStops) {
                val t = i / TopStops.toFloat()
                add(GradientStart * t to colour.copy(alpha = GradientTopAlpha * alpha * (1f - ease(t))))
            }
        } else {
            add(0f to colour.copy(alpha = 0f))
        }
        // And the rise to the bottom edge, on a curve rather than in segments.
        for (i in 1..GradientStops) {
            val t = i / GradientStops.toFloat()
            val position = GradientStart + (1f - GradientStart) * t
            add(position to colour.copy(alpha = alpha * ease(t).pow(GradientBias)))
        }
    }
    return background(Brush.verticalGradient(colorStops = stops.toTypedArray()))
}

/**
 * Smoothstep: zero slope at both ends, so neither the place the colour starts nor the place it
 * stops rising has an edge the eye can find.
 */
private fun ease(t: Float): Float = t * t * (3f - 2f * t)

/**
 * How much of the colour goes into the picture when a tile filters it rather than fading it.
 *
 * At 1f the picture keeps nothing of its own colour; at 0f it is left alone.
 */
const val FilterStrength = 0.85f

/** A flat coat of the same colour over the filter, which is what keeps the type readable and
 *  stops a very dark or very pale cover settling into grey once its own colour is gone. */
const val FilterWash = 0.22f

/**
 * A colour mixed *into* the picture across the whole tile — the fusion, not the fade.
 *
 * [BlendMode.Color] hands each half the job it is good at: hue and saturation come from
 * [colour], light and shade from the photograph. A sleeve keeps its shapes, its faces and its
 * lettering while giving up its own colour, which is what makes a shelf of different records
 * read as one section.
 *
 * The catch worth knowing before reaching for it: lightness is *not* part of the deal, so two
 * fills that differ only in how light they are come out of this identical. It suits the
 * accent, which has real chroma. It has nothing to work with on a step of the page — which is
 * why the tiles wearing one of those fade instead.
 *
 * [CompositingStrategy.Offscreen] is what makes it true rather than approximately true: a
 * blend mixes with whatever is already on the canvas, and without a layer of its own that is
 * the page behind the tile as much as the picture in it.
 */
fun Modifier.duotone(
    colour: Color,
    strength: Float = FilterStrength,
    wash: Float = FilterWash,
): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        drawRect(color = colour, alpha = strength, blendMode = BlendMode.Color)
        drawRect(color = colour, alpha = wash)
    }

/**
 * The design's diagonal bands, laid *over* a picture instead of standing in for one.
 *
 * `diagonalStripes` draws behind its content, which is right for a placeholder and useless
 * here — this one draws on top, and its bands are translucent so the sleeve reads through
 * them. The tile that would have shown stripes because it had no art shows the same stripes
 * over the art it now has, which is what keeps that slot recognisable on the shelf.
 */
fun Modifier.stripeFilter(colour: Color, bandWidth: Dp, alpha: Float): Modifier = drawWithCache {
    // The same geometry as diagonalStripes: a band measured along the 45 degree axis is
    // band*2/root two on each of x and y, and the negative y is what puts the bands on the
    // backslash diagonal rather than the forward one.
    val period = bandWidth.toPx() * 2f / sqrt(2f)
    val brush = Brush.linearGradient(
        colorStops = arrayOf(
            0f to colour.copy(alpha = alpha),
            0.5f to colour.copy(alpha = alpha),
            0.5f to Color.Transparent,
            1f to Color.Transparent,
        ),
        start = Offset.Zero,
        end = Offset(period, -period),
        tileMode = TileMode.Repeated,
    )
    onDrawWithContent {
        drawContent()
        drawRect(brush)
    }
}
