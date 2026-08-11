package com.hamgar.soundvibe.core.designsystem.theme

import androidx.compose.ui.graphics.Color
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * `oklch(L C H)`, converted to sRGB.
 *
 * The design specifies its accents and ambient washes in OKLCH, which Compose has no notion
 * of. Converting at runtime rather than pasting hex values is what lets the glow follow
 * whichever accent hue is selected — the palette is one lightness and chroma swept around the
 * hue circle, so the hue is the only thing that actually varies.
 *
 * @param lightness OKLCH `L`, 0..1.
 * @param chroma OKLCH `C`.
 * @param hueDegrees OKLCH `H`, in degrees.
 * @param gamutMap how to handle a colour sRGB cannot represent — see [oklch] usages.
 *   `true` reduces chroma until it fits, preserving hue and lightness. `false` clamps the
 *   offending channels, which is cheaper but bends the hue.
 */
fun oklch(
    lightness: Float,
    chroma: Float,
    hueDegrees: Float,
    alpha: Float = 1f,
    gamutMap: Boolean = true,
): Color {
    val hueRadians = hueDegrees * (PI / 180.0).toFloat()
    val cosH = cos(hueRadians)
    val sinH = sin(hueRadians)

    // Chroma reduction keeps the hue the design asked for and gives up only saturation, which
    // is what the accent swatches need — a violet that clipped its blue channel would drift
    // toward cyan and stop being violet.
    //
    // The glow deliberately opts out. Driving chroma past the gamut and letting the channels
    // clamp is what produces its character: the same push turns a yellow into a burnt orange
    // (its blue clamps away) and deepens a green (its red does), which is exactly the
    // behaviour the design shows as the glow is turned up. Reducing chroma instead would keep
    // every hue politely in place and lose the effect entirely.
    var usable = chroma
    if (gamutMap && !linearSrgbAt(lightness, chroma, cosH, sinH).isInGamut()) {
        var low = 0f
        var high = chroma
        // 20 halvings resolve chroma far finer than 8-bit output can show.
        repeat(20) {
            val mid = (low + high) / 2f
            if (linearSrgbAt(lightness, mid, cosH, sinH).isInGamut()) low = mid else high = mid
        }
        usable = low
    }

    // gammaEncode coerces into 0..1, so the non-mapped path clamps here.
    val (r, g, b) = linearSrgbAt(lightness, usable, cosH, sinH)
    return Color(gammaEncode(r), gammaEncode(g), gammaEncode(b), alpha)
}

/** Linear-light sRGB, which may fall outside 0..1 — see the gamut mapping in [oklch]. */
private fun linearSrgbAt(lightness: Float, chroma: Float, cosH: Float, sinH: Float): LinearRgb {
    val a = chroma * cosH
    val b = chroma * sinH

    // OKLab's inverse: to cone responses, cube, then the fixed matrix to linear sRGB.
    val lCone = lightness + 0.3963377774f * a + 0.2158037573f * b
    val mCone = lightness - 0.1055613458f * a - 0.0638541728f * b
    val sCone = lightness - 0.0894841775f * a - 1.2914855480f * b

    val l = lCone * lCone * lCone
    val m = mCone * mCone * mCone
    val s = sCone * sCone * sCone

    return LinearRgb(
        red = 4.0767416621f * l - 3.3077115913f * m + 0.2309699292f * s,
        green = -1.2684380046f * l + 2.6097574011f * m - 0.3413193965f * s,
        blue = -0.0041960863f * l - 0.7034186147f * m + 1.7076147010f * s,
    )
}

private data class LinearRgb(val red: Float, val green: Float, val blue: Float)

/** A hair of tolerance, so a channel landing at 1.0000001 does not cost a round of chroma. */
private fun LinearRgb.isInGamut(): Boolean {
    val tolerance = 0.0001f
    return red >= -tolerance && red <= 1f + tolerance &&
        green >= -tolerance && green <= 1f + tolerance &&
        blue >= -tolerance && blue <= 1f + tolerance
}

private fun gammaEncode(linear: Float): Float {
    val c = linear.coerceIn(0f, 1f)
    return if (c <= 0.0031308f) 12.92f * c else 1.055f * c.pow(1f / 2.4f) - 0.055f
}

private fun gammaDecode(encoded: Float): Float {
    val c = encoded.coerceIn(0f, 1f)
    return if (c <= 0.04045f) c / 12.92f else ((c + 0.055f) / 1.055f).pow(2.4f)
}

/* ── sRGB → OKLCH ─────────────────────────────────────────────────────────── */

/**
 * A colour in OKLCH, as [oklch] would take it.
 *
 * [hue] is in degrees, normalised to 0..360.
 */
data class Oklch(val lightness: Float, val chroma: Float, val hue: Float)

/**
 * The inverse of [oklch].
 *
 * Needed because a user-supplied accent arrives as a hex triple, whereas everything derived
 * from the accent — the ambient wash, the crate tints, the accent container — is written in
 * terms of its *hue*. Recovering L, C and H puts an arbitrary colour back on the same footing
 * as the six palette entries, which record their hue directly.
 *
 * Round-tripping through [oklch] is exact to within float error for any in-gamut colour; a
 * value that was gamut-mapped on the way out will of course come back with the reduced chroma
 * it actually got, not the one that was asked for.
 */
fun Color.toOklch(): Oklch {
    val r = gammaDecode(red)
    val g = gammaDecode(green)
    val b = gammaDecode(blue)

    // Linear sRGB → LMS cone responses, then the cube root that OKLab is defined on. This is
    // the forward direction of the matrix pair linearSrgbAt() inverts.
    val lCone = cbrt(0.4122214708f * r + 0.5363325363f * g + 0.0514459929f * b)
    val mCone = cbrt(0.2119034982f * r + 0.6806995451f * g + 0.1073969566f * b)
    val sCone = cbrt(0.0883024619f * r + 0.2817188376f * g + 0.6299787005f * b)

    val lightness = 0.2104542553f * lCone + 0.7936177850f * mCone - 0.0040720468f * sCone
    val a = 1.9779984951f * lCone - 2.4285922050f * mCone + 0.4505937099f * sCone
    val bAxis = 0.0259040371f * lCone + 0.7827717662f * mCone - 0.8086757660f * sCone

    val chroma = sqrt(a * a + bAxis * bAxis)
    // atan2(0, 0) is 0, so a pure grey reports hue 0 — a red. Callers that generate colour
    // from the hue must check the chroma first; see `isAchromatic` in AccentPalette.
    val hue = (atan2(bAxis, a) * (180.0 / PI).toFloat() + 360f) % 360f

    return Oklch(lightness, chroma, hue)
}

/** Kotlin common has no `cbrt`; the sign dance is because `pow` rejects negative bases. */
private fun cbrt(value: Float): Float =
    if (value < 0f) -((-value).pow(1f / 3f)) else value.pow(1f / 3f)
