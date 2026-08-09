package com.hamgar.soundvibe.core.designsystem.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.hamgar.soundvibe.domain.model.AccentChoice

/**
 * Every colour the app paints that Material has no slot for.
 *
 * A value class provided through [LocalSoundvibeColors] rather than a set of constants,
 * because the accent and the light/dark split are now user preferences — a component reading
 * a constant could never follow them.
 *
 * Surfaces sit only a few points away from the background: the design separates cards by a
 * soft [hairline] border and a large radius rather than by strong contrast. Pushing them
 * further apart makes the layout read as flat stacked panels instead of hardware.
 */
@Immutable
data class SoundvibeColorScheme(
    val isDark: Boolean,
    /** Page background, below the glow. */
    val ink: Color,
    /** A step above [ink], for pages the design lifts slightly (Settings). */
    val inkElevated: Color,
    /** The ambient wash behind a page — see [ambientGlow]. */
    val inkGlow: Color,
    val surface: Color,
    val surfaceElevated: Color,
    /** 1dp card borders. */
    val hairline: Color,
    val accent: Color,
    val accentContainer: Color,
    /**
     * The accent's OKLCH hue in degrees. Carried through because the ambient glow is
     * generated from it — the design writes the wash as `oklch(L C H)` sharing the accent's
     * hue, so a colour alone would not be enough to rebuild it at other lightnesses.
     */
    val accentHue: Float,
    /**
     * Multiplier on the ambient wash's chroma.
     *
     * 1 almost everywhere. It exists for accents whose wash needs more saturation than the
     * shared constants give to read as its own hue — near white, a low-chroma warm tint looks
     * like cream whatever hue it is actually at.
     */
    val glowChromaScale: Float,
    val textPrimary: Color,
    /** Artist lines, values. */
    val textSecondary: Color,
    /** Letterspaced section labels — a third text level below [textSecondary]. */
    val textMuted: Color,
    /**
     * The base for every translucent fill (switch tracks, segmented pills, dividers): white
     * on a dark scheme, near-black on a light one. Call sites apply their own alpha, so one
     * field keeps every overlay correct in both themes.
     */
    val overlay: Color,
    val cardRaisedTop: Color,
    val cardRaisedBottom: Color,
    /**
     * Placeholder artwork tints, chosen by hashing an id — see
     * [com.hamgar.soundvibe.core.designsystem.component.placeholderArtworkColor].
     */
    val avatarTints: List<Color>,
    val crateTints: List<Color>,
)

/*
 * The ambient wash, from the design:
 *
 *   radial-gradient(110% 70% at 50% -10%,
 *     oklch(0.42 0.10 H)   0%,
 *     oklch(0.24 0.05 H)  48%,
 *     rgba(0, 0, 0, 0)   100%)
 *
 * H is the accent's hue, so the glow follows whichever accent is chosen. The crest lives on
 * the scheme as `inkGlow`; the mid stop and the geometry are applied in `ambientGlow`.
 */
internal const val GlowCrestLightness = 0.42f
internal const val GlowCrestChroma = 0.10f
internal const val GlowMidLightness = 0.24f
internal const val GlowMidChroma = 0.05f

/** The same wash inverted for a light page — see [soundvibeLightColors]. */
internal const val LightGlowCrestLightness = 0.92f
internal const val LightGlowCrestChroma = 0.06f
internal const val LightGlowMidLightness = 0.97f
internal const val LightGlowMidChroma = 0.03f

/** The accent container tint — a wash of the same hue, light enough to carry dark text. */
internal const val LightAccentContainerLightness = 0.93f
internal const val LightAccentContainerChroma = 0.055f

private val DarkAvatarTints = listOf(
    Color(0xFF3D4A63),
    Color(0xFF5A4459),
    Color(0xFF3E5C48),
    Color(0xFF6B4A35),
    Color(0xFF44405E),
    Color(0xFF4A5A5C),
)

private val DarkCrateTints = listOf(
    Color(0xFF3A3A3E),
    Color(0xFFA8BDB0),
    Color(0xFFC4A484),
    Color(0xFF7E8AA3),
    Color(0xFFB0A0B8),
    Color(0xFF8C9A7E),
)

fun soundvibeDarkColors(accent: AccentChoice = AccentChoice.VIOLET): SoundvibeColorScheme {
    val ink = Color(0xFF000000)
    val hue = accent.hue.toFloat()
    val accentValue = accentColor(accent)
    return SoundvibeColorScheme(
    isDark = true,
    ink = ink,
    inkElevated = Color(0xFF121216),
    // The design's own crest colour for the ambient wash, at the accent's hue. The rest of
    // the gradient is built from this hue too — see `glowStops` in SoundvibeTheme.
    inkGlow = oklch(GlowCrestLightness, GlowCrestChroma, hue),
    surface = Color(0xFF0D0D11),
    surfaceElevated = Color(0xFF0D0D11),
    hairline = Color(0xFF26262C),
    accent = accentValue,
    accentContainer = accentValue.darken(0.72f),
    accentHue = hue,
    // The dark wash is the design's own and needs no correction.
    glowChromaScale = 1f,
    textPrimary = Color(0xFFFFFFFF),
    textSecondary = Color(0xFF8B8B93),
    textMuted = Color(0xFF6B6B74),
    overlay = Color.White,
    cardRaisedTop = Color(0xFF24242B),
    cardRaisedBottom = Color(0xFF18181E),
    avatarTints = DarkAvatarTints,
    crateTints = DarkCrateTints,
    )
}

/**
 * The light counterpart.
 *
 * **This palette is derived, not designed.** The spec only ever shipped the dark mockups, so
 * these values are the dark scheme's roles inverted at equivalent contrast. Replace them
 * wholesale when a light design lands — every component reads through
 * [SoundvibeColorScheme], so nothing else has to change.
 */
fun soundvibeLightColors(accent: AccentChoice = AccentChoice.VIOLET): SoundvibeColorScheme {
    val ink = Color(0xFFFFFFFF)
    // Leans toward the light accent's own hue where the two differ — see lightGlowHue(). For
    // every accent but ACID this is exactly the palette hue.
    val hue = lightGlowHue(accent)
    return SoundvibeColorScheme(
    isDark = false,
    ink = ink,
    inkElevated = Color(0xFFFFFFFF),
    // The design's wash is written for a dark page; at those lightnesses it would read as a
    // stain here, so the light scheme keeps the hue and inverts the lightness.
    inkGlow = oklch(LightGlowCrestLightness, LightGlowCrestChroma, hue),
    surface = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFFFFFFF),
    hairline = Color(0xFFE0E0E8),
    // Solved per hue rather than scaled down from the swatch — see lightAccent().
    accent = lightAccentColor(accent),
    accentContainer = oklch(LightAccentContainerLightness, LightAccentContainerChroma, hue),
    accentHue = hue,
    glowChromaScale = lightGlowChromaScale(accent),
    textPrimary = Color(0xFF121218),
    textSecondary = Color(0xFF5B5B66),
    textMuted = Color(0xFF83838D),
    overlay = Color(0xFF14141A),
    cardRaisedTop = Color(0xFFFFFFFF),
    cardRaisedBottom = Color(0xFFEFEFF4),
    avatarTints = DarkAvatarTints,
    crateTints = DarkCrateTints,
    )
}

/** Toward black by [fraction]; 0 leaves the colour alone, 1 is black. */
private fun Color.darken(fraction: Float) = Color(
    red = red * (1f - fraction),
    green = green * (1f - fraction),
    blue = blue * (1f - fraction),
    alpha = alpha,
)


/**
 * `static` because the whole scheme is replaced at once when the theme or accent changes.
 * The reading composables all need to recompose anyway, so there is nothing for finer-grained
 * invalidation to save.
 */
val LocalSoundvibeColors = staticCompositionLocalOf { soundvibeDarkColors() }

/**
 * The palette, read from the current theme.
 *
 * Kept as an object with the same member names the constants used to have, so every existing
 * `SoundvibeColors.Accent` call site reads the live scheme without being rewritten. The
 * getters are composable, which means they can only be read from a composable — a top-level
 * `val` initialised from one will not compile, and that is the point: such a value could
 * never follow a theme change.
 */
object SoundvibeColors {
    val Ink: Color @Composable @ReadOnlyComposable get() = LocalSoundvibeColors.current.ink
    val InkElevated: Color @Composable @ReadOnlyComposable get() = LocalSoundvibeColors.current.inkElevated
    val InkGlow: Color @Composable @ReadOnlyComposable get() = LocalSoundvibeColors.current.inkGlow
    val Surface: Color @Composable @ReadOnlyComposable get() = LocalSoundvibeColors.current.surface
    val SurfaceElevated: Color @Composable @ReadOnlyComposable get() = LocalSoundvibeColors.current.surfaceElevated
    val Hairline: Color @Composable @ReadOnlyComposable get() = LocalSoundvibeColors.current.hairline
    val Accent: Color @Composable @ReadOnlyComposable get() = LocalSoundvibeColors.current.accent
    val AccentContainer: Color @Composable @ReadOnlyComposable get() = LocalSoundvibeColors.current.accentContainer
    val TextPrimary: Color @Composable @ReadOnlyComposable get() = LocalSoundvibeColors.current.textPrimary
    val TextSecondary: Color @Composable @ReadOnlyComposable get() = LocalSoundvibeColors.current.textSecondary
    val TextMuted: Color @Composable @ReadOnlyComposable get() = LocalSoundvibeColors.current.textMuted
    val Overlay: Color @Composable @ReadOnlyComposable get() = LocalSoundvibeColors.current.overlay
    val CardRaisedTop: Color @Composable @ReadOnlyComposable get() = LocalSoundvibeColors.current.cardRaisedTop
    val CardRaisedBottom: Color @Composable @ReadOnlyComposable get() = LocalSoundvibeColors.current.cardRaisedBottom
    val AvatarTints: List<Color> @Composable @ReadOnlyComposable get() = LocalSoundvibeColors.current.avatarTints
    val CrateTints: List<Color> @Composable @ReadOnlyComposable get() = LocalSoundvibeColors.current.crateTints
}
