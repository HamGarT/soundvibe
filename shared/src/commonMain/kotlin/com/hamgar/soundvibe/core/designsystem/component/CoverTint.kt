package com.hamgar.soundvibe.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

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
const val GradientStart = 0.06f

/** How solid the colour is by the bottom edge, where the name sits. */
const val GradientBottomAlpha = 1f

/**
 * The knee: where the ramp is already most of the way to solid.
 *
 * A straight run from [GradientStart] to the bottom edge is only half opaque at half height,
 * which is why the whole thing read as a wash rather than as colour. Bending it here puts the
 * weight in the lower half — the picture still comes through where it is a picture, and the
 * bottom is properly the tile's colour rather than a veil over the sleeve.
 */
private const val GradientKnee = 0.38f
private const val GradientKneeAlpha = 0.88f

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
fun Modifier.coverGradient(colour: Color, alpha: Float = GradientBottomAlpha): Modifier =
    background(
        Brush.verticalGradient(
            0f to colour.copy(alpha = GradientTopAlpha * alpha),
            GradientStart to Color.Transparent,
            GradientKnee to colour.copy(alpha = GradientKneeAlpha * alpha),
            1f to colour.copy(alpha = alpha),
        ),
    )
