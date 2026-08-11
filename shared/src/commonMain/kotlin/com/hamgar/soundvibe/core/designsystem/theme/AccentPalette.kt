package com.hamgar.soundvibe.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.hamgar.soundvibe.domain.model.AccentChoice

/** The lightness and chroma every accent shares — `oklch(0.76 0.13 H)` in the design. */
private const val AccentLightness = 0.76f
private const val AccentChroma = 0.13f

/**
 * Computed once per process rather than on demand: [oklch] runs a gamut-mapping search, and
 * the six results never change.
 */
private val accentColors: Map<AccentChoice, Color> =
    AccentChoice.entries.associateWith { oklch(AccentLightness, AccentChroma, it.hue.toFloat()) }

/**
 * The colour behind each [AccentChoice].
 *
 * Derived from the choice's hue rather than stored as hex, so the palette and the ambient
 * glow are generated from the same OKLCH values the design is written in. One lightness, one
 * chroma, six hues — which is what keeps them reading as one set rather than six unrelated
 * colours.
 *
 * [AccentChoice.VIOLET] (hue 265) is outside the sRGB gamut at this chroma; [oklch] backs its
 * chroma off rather than clipping the blue channel, which would drift the hue toward cyan.
 */
fun accentColor(choice: AccentChoice): Color = accentColors.getValue(choice)

/* ── The light-scheme accent ──────────────────────────────────────────────── */

/**
 * A chroma no hue can reach, so [oklch]'s gamut mapping hands back the most saturated colour
 * sRGB actually holds at that lightness.
 */
private const val UnreachableChroma = 0.40f

/**
 * How much contrast the accent must keep against a white page.
 *
 * 3.5 rather than 4.5: this colour is used for letterspaced mono labels, borders, chips and
 * highlights — WCAG's non-text and large-text bar is 3:1, and the body copy on these screens
 * is [SoundvibeColorScheme.textPrimary], not the accent. The extra half point is headroom.
 */
private const val LightAccentMinContrast = 3.5f

private fun mostSaturatedAt(lightness: Float, hue: Float): Color =
    oklch(lightness, UnreachableChroma, hue)

private fun contrastOnWhite(color: Color): Float = 1.05f / (color.luminance() + 0.05f)

/**
 * The accent as drawn on a light page — the *largest* lightness that still clears
 * [LightAccentMinContrast], at whatever chroma sRGB allows there.
 *
 * Solved per hue rather than fixed, because sRGB's chroma ceiling is violently uneven around
 * the hue circle. At lightness 0.54 a magenta reaches chroma 0.25 while an amber tops out at
 * 0.11 and a cyan at 0.11 — so a single lightness that flatters one hue starves another, and
 * the starved ones come out muddy. Worse, the darker a warm hue gets the browner it reads: a
 * dark yellow *is* brown, no matter how much chroma is thrown at it.
 *
 * Taking the largest lightness that still meets the floor inverts that. Each hue sits as
 * light — and therefore as vivid — as legibility permits, and the search is monotonic because
 * contrast falls as lightness rises.
 */
private fun lightAccent(hue: Float): Color {
    var low = 0.30f
    var high = 0.88f
    repeat(20) {
        val mid = (low + high) / 2f
        if (contrastOnWhite(mostSaturatedAt(mid, hue)) >= LightAccentMinContrast) {
            low = mid
        } else {
            high = mid
        }
    }
    return mostSaturatedAt(low, hue)
}

/**
 * Hand-picked light-scheme accents, overriding [lightAccent] for the two hues where the
 * solver's answer was not the one wanted.
 *
 * Neither is reachable by retuning the search, which is why they are values rather than
 * parameters:
 *
 * - **ACID** is `oklch(0.67 0.222 37)` — hue 37, a full 48° from the palette's 85. OKLCH 85 is
 *   an amber, and a legible amber on white is unavoidably gold-brown; this is a deliberate
 *   swing to orange for the light scheme only. It is the one place a hue differs between the
 *   two schemes, so the glow — generated from [AccentChoice.hue] — stays amber here while the
 *   text reads orange.
 * - **ROSE** is `oklch(0.734 0.236 337)`, holding the palette hue but sitting lighter than
 *   [LightAccentMinContrast] allows.
 *
 * Both land near 3.1:1 against white — WCAG's floor for non-text and large text, and under
 * the headroom the solver keeps. Acceptable for labels and borders; not for body copy, which
 * uses [SoundvibeColorScheme.textPrimary] anyway.
 */
private val LightAccentOverrides: Map<AccentChoice, LightAccentOverride> = mapOf(
    // Chroma scaled up as well as the hue moved: a warm hue needs more of it than a cool one
    // before it reads as orange rather than as cream, so hue alone could not get this out of
    // yellow. Modest next to the 1.8 this was when the light wash sat at lightness 0.92 — most
    // of the lift it was compensating for now lives in [LightGlowCrestLightness], and stacking
    // both would drive ACID so far past the sRGB ceiling that channel clamping flattens it back
    // toward salmon.
    AccentChoice.ACID to LightAccentOverride(Color(0xFFFF4F00), hue = 37.4f, glowChromaScale = 1.25f),
    AccentChoice.ROSE to LightAccentOverride(Color(0xFFFF5FDE), hue = 336.8f),
)

/**
 * An override, the hue it sits at, and how much the wash's chroma should be scaled for it.
 *
 * The hue is carried rather than measured back out of the colour: recovering it would mean
 * inverting the whole sRGB → OKLCH conversion for a number already known when the value was
 * chosen.
 */
private data class LightAccentOverride(
    val color: Color,
    val hue: Float,
    val glowChromaScale: Float = 1f,
)

/**
 * How far the light-scheme glow leans from the palette hue toward the override's.
 *
 * Full lean: an override exists precisely because the palette hue was wrong for a light page,
 * so the wash has no reason to sit anywhere between the two. Kept as a constant rather than
 * inlined because a partial lean is the obvious thing to reach for if a future override is a
 * smaller correction than ACID's.
 */
private const val LightGlowHueLean = 1.0f

/** Computed once: [lightAccent] runs a search whose inner step is itself a search. */
private val lightAccentColors: Map<AccentChoice, Color> =
    AccentChoice.entries.associateWith { choice ->
        LightAccentOverrides[choice]?.color ?: lightAccent(choice.hue.toFloat())
    }

/**
 * The hue the light scheme's ambient wash is generated at.
 *
 * Identical to [AccentChoice.hue] for every accent whose light value keeps the palette hue;
 * only an override with a genuinely different hue moves it, and then only partway. The dark
 * scheme always uses the palette hue.
 */
fun lightGlowHue(choice: AccentChoice): Float {
    val override = LightAccentOverrides[choice] ?: return choice.hue.toFloat()
    return lerpHue(choice.hue.toFloat(), override.hue, LightGlowHueLean)
}

/**
 * How much to scale the light wash's chroma for this accent.
 *
 * 1 for everything without an override, so the five accents whose wash already reads correctly
 * are untouched.
 */
fun lightGlowChromaScale(choice: AccentChoice): Float =
    LightAccentOverrides[choice]?.glowChromaScale ?: 1f

/** Interpolates the short way round the circle, so a lean across 0° does not travel 340°. */
private fun lerpHue(from: Float, to: Float, fraction: Float): Float {
    val delta = ((to - from + 540f) % 360f) - 180f
    return (from + delta * fraction + 360f) % 360f
}

fun lightAccentColor(choice: AccentChoice): Color = lightAccentColors.getValue(choice)

/* ── Resolved accents ─────────────────────────────────────────────────────── */

/**
 * Everything the two colour schemes need from an accent, whichever way it was chosen.
 *
 * The six presets and a hand-entered hex arrive by completely different routes — one is a hue
 * looked up in a table of tuned values, the other an arbitrary sRGB triple — but the schemes
 * should not care which. Resolving both to this shape first is what keeps
 * [soundvibeDarkColors] and [soundvibeLightColors] free of that distinction.
 *
 * The hue is carried separately per scheme because they genuinely differ: see [lightGlowHue].
 */
@Immutable
data class AccentSpec(
    val dark: Color,
    val light: Color,
    val darkHue: Float,
    val lightHue: Float,
    val glowChromaScale: Float,
)

/** The preset path — exactly the values the palette shipped with, overrides included. */
fun accentSpec(choice: AccentChoice): AccentSpec = AccentSpec(
    dark = accentColor(choice),
    light = lightAccentColor(choice),
    darkHue = choice.hue.toFloat(),
    lightHue = lightGlowHue(choice),
    glowChromaScale = lightGlowChromaScale(choice),
)

/**
 * Below this OKLCH chroma a colour has no meaningful hue — [Color.toOklch] reports 0° for a
 * true grey, which is a red, and generating a wash from that would tint the whole app a colour
 * the user plainly did not pick.
 */
private const val AchromaticChroma = 0.01f

/**
 * A hand-entered accent.
 *
 * **The colour is used literally on the dark scheme.** That is the point of the feature: a hex
 * field that quietly returned a different colour would be worse than no hex field. The dark
 * page is black, so all but the very darkest entries are legible on it, and the ones that are
 * not are visibly the user's own doing.
 *
 * **The light scheme cannot afford the same.** Its page is white, and roughly half of all sRGB
 * is illegible there — every pastel, every light warm hue, anything above about L 0.8. So the
 * colour is kept if it clears [LightAccentMinContrast] and darkened along its own hue until it
 * does if not, which is the same bar [lightAccent] holds the presets to. Hue and chroma are
 * preserved, so it stays recognisably the chosen colour rather than becoming a different one.
 */
fun customAccentSpec(hex: String): AccentSpec {
    val color = accentColorFromHex(hex)
    val (_, chroma, hue) = color.toOklch()
    return AccentSpec(
        dark = color,
        light = legibleOnWhite(color),
        darkHue = hue,
        lightHue = hue,
        // A grey accent gets a grey wash rather than a red one. Zero is safe here in a way it
        // is not for GlowLevel.OFF — that short-circuits to no gradient at all, whereas this
        // still paints the lightness ramp, just without a tint.
        glowChromaScale = if (chroma < AchromaticChroma) 0f else 1f,
    )
}

/**
 * `RRGGBB` to a [Color].
 *
 * Takes the canonical form from [com.hamgar.soundvibe.domain.model.AccentHex] and does not
 * re-validate it — a value that reached the palette has already been through the normaliser at
 * both the settings screen and the repository. The fallback exists so a bug upstream degrades
 * to the default accent instead of throwing inside composition.
 */
internal fun accentColorFromHex(hex: String): Color {
    val parsed = hex.removePrefix("#").toLongOrNull(radix = 16)
        ?: return accentColor(AccentChoice.VIOLET)
    return Color(0xFF000000L or parsed)
}

/**
 * [color] darkened along its own hue until it is readable on a white page, or returned as-is
 * if it already is.
 *
 * The search is on lightness alone at the colour's own chroma, mirroring [lightAccent] — but
 * that one maximises lightness from a fixed chroma ceiling, whereas this one is looking for
 * the *smallest* correction to a colour the user chose. So it walks down from where they put
 * it rather than solving the whole range: the answer is the highest lightness at or below
 * theirs that clears the bar, which keeps a colour that barely fails from being dragged far
 * darker than it needs to be.
 */
private fun legibleOnWhite(color: Color): Color {
    if (contrastOnWhite(color) >= LightAccentMinContrast) return color

    val (lightness, chroma, hue) = color.toOklch()
    var low = 0f
    var high = lightness
    repeat(20) {
        val mid = (low + high) / 2f
        // Contrast falls as lightness rises, so anything passing sets the new floor.
        if (contrastOnWhite(oklch(mid, chroma, hue)) >= LightAccentMinContrast) low = mid else high = mid
    }
    return oklch(low, chroma, hue)
}

/**
 * The accent for the current settings: the custom hex when one is set, the preset otherwise.
 *
 * Resolved in one place so the theme, the settings preview and anything else that needs to
 * know what colour is actually in force cannot disagree about the precedence.
 */
fun resolveAccent(choice: AccentChoice, customHex: String?): AccentSpec =
    customHex?.let { customAccentSpec(it) } ?: accentSpec(choice)
