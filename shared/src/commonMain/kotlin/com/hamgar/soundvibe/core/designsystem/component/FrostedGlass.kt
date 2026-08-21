package com.hamgar.soundvibe.core.designsystem.component

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * How far out of focus the background goes at the middle of the slider.
 *
 * The design's own weight, and the number the slider returns to at 50 — the same convention
 * [filmGrain]'s strength uses, and for the same reason: a scale whose intended value sat at one
 * end would be a knob that only turns one way.
 *
 * Wide enough that the photograph stops being a picture you read and becomes colour and shape
 * behind the app, which is the whole point. Narrower and it looks like a photo that failed to
 * focus rather than one seen through glass.
 */
private val MidRadius = 24.dp

/**
 * The slider's percentage as a blur radius, with 50 landing on [MidRadius] and 100 on twice it.
 *
 * Straight-line, unlike the grain's curve. Grain needed a bend because it controls an alpha and
 * the interesting differences all live down at the faint end; a blur radius is a distance, the
 * eye reads it as one, and bending it would only make the slider lie about what it is doing.
 */
private fun radiusFor(strength: Int): Dp = MidRadius * (strength.coerceIn(0, 100) / 50f)

/**
 * Frosts whatever this modifier's content draws — the app's background photograph.
 *
 * **No capture, no layers.** This blurs the node's *own* content, which is exactly what
 * [androidx.compose.ui.draw.blur] does and exactly why it is the right tool here. The hard
 * version of this problem — blurring what is *behind* something, as glassmorphism usually means
 * — needs the content behind recorded into a `GraphicsLayer` first. A background has nothing
 * behind it, so none of that applies.
 *
 * **The tint is already there.** Frosted glass is scattering plus a wash, and the wash is
 * `AppSettings.backgroundScrim`, which dims the photograph toward the page colour. Adding
 * another one here would be a second strength control fighting that slider — see
 * [BackgroundImage], where this lands under the scrim so the two compose in that order.
 *
 * Only the photograph. With no image set the backdrop is a page fill and the ambient glow, and
 * both are smooth gradients: a blurred gradient is the same gradient, so there is nothing here
 * to buy. That is a fact about smooth fills rather than a limitation to work around — see the
 * same argument in [GlassCard].
 *
 * @param enabled false paints nothing extra at all — no layer is made and no blur is run.
 */
fun Modifier.frostedGlass(enabled: Boolean, strength: Int): Modifier =
    if (!enabled || strength <= 0) {
        this
    } else {
        blur(
            radius = radiusFor(strength),
            // Rectangle, not Unbounded: it clips the result to the content and clamps at the
            // edges. Unbounded samples transparent black from outside the bounds, which on a
            // full-screen image would draw a dark vignette down all four sides.
            edgeTreatment = BlurredEdgeTreatment.Rectangle,
        )
    }
