package com.hamgar.soundvibe.core.designsystem.component

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import com.hamgar.soundvibe.domain.model.AppSettings
import com.hamgar.soundvibe.domain.model.FilmGrainScope
import kotlin.math.ln
import kotlin.math.pow

/**
 * The grain settings in force, for everything that draws it away from the app root — the
 * scrim, and the three screens that paint a page of their own over the backdrop.
 *
 * A composition local because those places are screens deep, in components that know nothing
 * about preferences; threading it through would put a settings argument on every sheet in the
 * codebase. Both values travel together because nowhere needs one without the other.
 */
val LocalFilmGrain = compositionLocalOf { FilmGrainSettings() }

/** [FilmGrainScope] and its strength, as one value — see [LocalFilmGrain]. */
@Immutable
data class FilmGrainSettings(
    val scope: FilmGrainScope = FilmGrainScope.EVERYWHERE,
    /** Percent, where 50 is the design's own weight — see [AppSettings.filmGrainStrength]. */
    val strength: Int = 50,
) {
    /** True when the grain belongs on the app's backgrounds rather than over everything. */
    val onBackdrop: Boolean get() = scope == FilmGrainScope.BACKDROP
}

/**
 * The side of the noise tile, in pixels.
 *
 * A tile is what makes this cheap — one small texture repeated across the screen instead of a
 * screenful of noise regenerated per frame. 128 is the smallest that does not read as a
 * pattern: at 64 the eye starts finding the repeat in the flat areas, and every doubling costs
 * four times the pixels to build.
 */
private const val TileSize = 128

/** The brightest a single speck can be. The texture as a whole sits far below this. */
private const val MaxSpeckAlpha = 0.55f

/**
 * How much of the tile lands on screen at the middle of the slider.
 *
 * The texture is meant to be felt rather than seen: at this weight nothing on the page looks
 * *noisy*, and only a second look finds the sand in it. It is the design's own value, and the
 * one the slider returns to at 50.
 */
private const val MidStrength = 0.30f

/**
 * The curve that turns the slider's percentage into an alpha.
 *
 * Fixed by two points: 50 has to land on [MidStrength], because that is the weight the texture
 * was drawn at and the number the user is told to come back to, and 100 has to reach full
 * opacity, because the top of a range should be the loudest the thing can be. A straight line
 * through both is impossible — it would have to bend — so the percentage is raised to the
 * power that passes through them:
 *
 *     0.5 ^ k = MidStrength   →   k = ln(MidStrength) / ln(0.5)
 *
 * Derived rather than written as `1.737` so that retuning [MidStrength] moves the curve with
 * it instead of quietly shifting where the middle of the slider lands.
 *
 * The shape is right for what it controls, too: the bottom half changes slowly, where small
 * differences in a texture this faint are all that matter, and the top half climbs fast into
 * the heavy end.
 */
private val StrengthExponent = ln(MidStrength) / ln(0.5f)

/**
 * The slider's percentage as an alpha, with 50 landing on [MidStrength] and 100 on full.
 *
 * Full opacity is a legitimate setting here and not an accident: the tile is sparse and its
 * brightest speck is [MaxSpeckAlpha], so even undimmed it stays a scattering rather than
 * turning the screen to static.
 */
private fun alphaFor(strength: Int): Float =
    (strength.coerceIn(0, 100) / 100f).pow(StrengthExponent)

/**
 * The grain, built once for the process.
 *
 * Sixteen thousand one-pixel rects is not something to do per frame, or even per screen — but
 * done once, behind `lazy`, it is a few milliseconds at startup and nothing ever again. There
 * is no common-code API for writing pixels into an [ImageBitmap], so drawing them is the
 * portable way to fill one.
 *
 * **Salt and pepper, not just salt.** Half the specks are white and half black, which is what
 * lets one texture sit over anything: white alone disappears on a light page and turns a dark
 * one milky, while a mix reads as grain over a photograph, a black scrim and a white sheet
 * alike. It is also what film actually looks like — grain is silver crystals, and they land on
 * both sides of the exposure.
 *
 * The values come from an integer hash rather than a random source: the same grain every run,
 * on every platform, with nothing to seed.
 */
private val grainTile: ImageBitmap by lazy {
    val bitmap = ImageBitmap(TileSize, TileSize)
    val canvas = Canvas(bitmap)
    val paint = Paint()
    var state = -0x61c88647

    for (y in 0 until TileSize) {
        for (x in 0 until TileSize) {
            state = state * 1664525 + 1013904223
            val noise = ((state ushr 16) and 0xFF) / 255f
            val sign = (state ushr 8) and 1

            // Most of the tile stays clear and a minority of pixels carry a speck. Grain is
            // sparse by nature — a value on every pixel is not film, it is fog — and the curve
            // is cubed so the bright ones are rare rather than merely brighter.
            val intensity = noise * noise * noise
            paint.color = (if (sign == 0) Color.White else Color.Black)
                .copy(alpha = intensity * MaxSpeckAlpha)
            canvas.drawRect(
                left = x.toFloat(),
                top = y.toFloat(),
                right = x + 1f,
                bottom = y + 1f,
                paint = paint,
            )
        }
    }
    bitmap
}

/**
 * Lays film grain over everything drawn inside this modifier.
 *
 * Used in exactly two places, one per answer in [FilmGrainScope]: the app root, where it goes
 * over the whole picture, and the scrim, where it goes under the sheet standing on it. Never
 * on an ordinary component — grain applied per surface would stop at every edge, and two
 * overlapping surfaces would show it twice as strongly where they meet, which is the one thing
 * a single sheet of film cannot do.
 *
 * It never moves. A flat fill is the flattest thing a screen can show, and a scattering of
 * specks at one device pixel each is what turns it from a colour into a surface. Anything
 * animated here would be over the entire app, permanently, which is the definition of
 * distraction.
 *
 * Purely visual: the texture is painted after the content and takes no pointer input, so
 * nothing underneath notices it is there.
 *
 * @param enabled false paints nothing at all — no brush is built and no extra draw is made.
 */
fun Modifier.filmGrain(enabled: Boolean, strength: Int): Modifier =
    if (!enabled || strength <= 0) this else drawWithCache {
        val brush = grainBrush()
        val alpha = alphaFor(strength)
        onDrawWithContent {
            drawContent()
            drawRect(brush = brush, alpha = alpha)
        }
    }

/**
 * The same grain, laid *under* whatever this node draws inside it.
 *
 * For a surface that paints its own opaque page — Settings and Advanced appearance both lift a
 * gradient over the app's backdrop, and the Lyrics editor does the same. In
 * [FilmGrainScope.BACKDROP] mode the root's backdrop layer is covered by those pages, so each
 * carries the texture itself; placed at the end of the chain that paints the page, this lands
 * on the gradient and every row of content is then drawn over it.
 *
 * Not interchangeable with [filmGrain]: that one paints over the content, which in this mode is
 * exactly what must not happen.
 */
fun Modifier.filmGrainBehind(enabled: Boolean, strength: Int): Modifier =
    if (!enabled || strength <= 0) this else drawWithCache {
        val brush = grainBrush()
        val alpha = alphaFor(strength)
        onDrawBehind {
            drawRect(brush = brush, alpha = alpha)
        }
    }

/**
 * The tile repeated in both directions — one draw call, whatever the screen size.
 *
 * Its pixels are device pixels, so the speck size follows the display rather than the layout:
 * grain that scaled with density would be dots on a phone and blocks on a tablet.
 */
private fun grainBrush(): ShaderBrush =
    ShaderBrush(ImageShader(grainTile, TileMode.Repeated, TileMode.Repeated))
