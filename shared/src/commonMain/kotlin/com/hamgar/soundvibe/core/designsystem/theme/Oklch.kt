package com.hamgar.soundvibe.core.designsystem.theme

import androidx.compose.ui.graphics.Color
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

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
