package com.hamgar.soundvibe.core.designsystem.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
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
    /**
     * The scheme's own page colour, below the glow.
     *
     * Also the app's *contrast* colour: the check in the playlist picker, the ring around an
     * avatar and text on an accent fill are all this. That dual role is why a user-chosen
     * background does not land here — see [page].
     */
    val ink: Color,
    /** A step above [ink], for pages the design lifts slightly (Settings). */
    val inkElevated: Color,
    /**
     * What the page is actually painted in — [ink] unless the user has chosen a background
     * colour, which replaces this and nothing else.
     *
     * Everything that means "the page" reads this: the app root, the lifted pages, the fill a
     * background photograph is dimmed toward. Everything that means "the opposite of the
     * content" goes on reading [ink].
     */
    val page: Color,
    /** [page]'s lifted step, standing in for [inkElevated] wherever a page is lifted. */
    val pageElevated: Color,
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

/**
 * The same wash inverted for a light page — see [soundvibeLightColors].
 *
 * Not a mirror of the dark values, because the two schemes are not equally forgiving. On black
 * the wash has the whole range above the page to climb into; on white it has only the sliver
 * below, so a literal inversion of the dark stops lands within a few percent of the page and
 * reads as nothing at all.
 *
 * **Lightness is the lever here, not chroma.** sRGB's chroma ceiling collapses as lightness
 * approaches 1: at 0.92 every hue but mint tops out around C 0.04, so asking for more only
 * clamps a channel and bends the hue toward whichever primary saturated — violet arriving as
 * sky blue. Dropping the crest to 0.865 roughly doubles the chroma actually available *and*
 * deepens the tint, which is why the wash now reads as the accent rather than as a grey haze.
 * The crest sits at ~1.6:1 against white where it used to sit at ~1.3:1.
 *
 * Chroma is still set a little past the ceiling for the warm and cool hues, deliberately: the
 * clamp is the same character the dark scheme relies on, and the hues with real headroom (mint)
 * get to use it.
 *
 * The floor on lightness is [SoundvibeColorScheme.textPrimary] sitting on top of this: push the
 * crest much darker and the wash starts eating the contrast body copy near the top of the page
 * depends on.
 */
internal const val LightGlowCrestLightness = 0.865f
internal const val LightGlowCrestChroma = 0.12f
internal const val LightGlowMidLightness = 0.945f
internal const val LightGlowMidChroma = 0.055f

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

/**
 * Crate tile tints: the page background at five steps.
 *
 * The accent is deliberately **not** in this list. It belongs to the first tile in the grid and
 * only ever that one — see `CratesGrid` — so putting it in a hashed palette would both scatter
 * it to an arbitrary tile and risk a second accent tile elsewhere in the grid.
 *
 * Was a fixed list of six unrelated colours — sage, tan, mauve — which owed nothing to the
 * accent and did not move when the theme did, so the grid was the one place in the app that
 * ignored both user preferences at once. It also meant the light scheme showed near-black
 * tiles, because it borrowed the dark scheme's list wholesale.
 *
 * These carry a whisper of the accent's hue rather than being true greys. At this chroma it
 * never reads as colour — it reads as the tiles belonging to the same room as the glow, which
 * is what stops five background steps looking like a rendering fault.
 *
 * The lightness steps are deliberately not monotonic: the tint is chosen by hashing the
 * playlist id, so a ramp in order would put near-identical neighbours next to each other in
 * the grid whenever two ids happened to hash adjacently.
 */
private fun crateTints(hue: Float, isDark: Boolean): List<Color> {
    val chroma = if (isDark) DarkCrateChroma else LightCrateChroma
    val lightnesses = if (isDark) DarkCrateLightnesses else LightCrateLightnesses
    return lightnesses.map { oklch(it, chroma, hue) }
}

/** Near-black to dark charcoal — the dark page, lifted. */
private val DarkCrateLightnesses = listOf(0.20f, 0.29f, 0.23f, 0.32f, 0.26f)

/** White to light grey — the light page, dropped. */
private val LightCrateLightnesses = listOf(0.965f, 0.905f, 0.945f, 0.885f, 0.925f)

// Lower on the light scheme for the same reason the ambient wash is: near white, a given
// chroma reads as far more colour than it does near black.
private const val DarkCrateChroma = 0.018f
private const val LightCrateChroma = 0.012f

fun soundvibeDarkColors(accent: AccentChoice = AccentChoice.VIOLET): SoundvibeColorScheme =
    soundvibeDarkColors(accentSpec(accent))

fun soundvibeDarkColors(accent: AccentSpec): SoundvibeColorScheme {
    val ink = Color(0xFF000000)
    val hue = accent.darkHue
    val accentValue = accent.dark
    return SoundvibeColorScheme(
    isDark = true,
    ink = ink,
    inkElevated = Color(0xFF121216),
    // The scheme's own page, unless SoundvibeTheme is given a background colour to put here.
    page = ink,
    pageElevated = Color(0xFF121216),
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
    crateTints = crateTints(hue, isDark = true),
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
fun soundvibeLightColors(accent: AccentChoice = AccentChoice.VIOLET): SoundvibeColorScheme =
    soundvibeLightColors(accentSpec(accent))

fun soundvibeLightColors(accent: AccentSpec): SoundvibeColorScheme {
    val ink = Color(0xFFFFFFFF)
    // Leans toward the light accent's own hue where the two differ — see lightGlowHue(). For
    // every accent but ACID this is exactly the palette hue.
    val hue = accent.lightHue
    return SoundvibeColorScheme(
    isDark = false,
    ink = ink,
    inkElevated = Color(0xFFFFFFFF),
    // The scheme's own page, unless SoundvibeTheme is given a background colour to put here.
    page = ink,
    pageElevated = Color(0xFFFFFFFF),
    // The design's wash is written for a dark page; at those lightnesses it would read as a
    // stain here, so the light scheme keeps the hue and inverts the lightness.
    inkGlow = oklch(LightGlowCrestLightness, LightGlowCrestChroma, hue),
    surface = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFFFFFFF),
    hairline = Color(0xFFE0E0E8),
    // Solved per hue rather than scaled down from the swatch — see lightAccent().
    accent = accent.light,
    accentContainer = oklch(LightAccentContainerLightness, LightAccentContainerChroma, hue),
    accentHue = hue,
    glowChromaScale = accent.glowChromaScale,
    textPrimary = Color(0xFF121218),
    textSecondary = Color(0xFF5B5B66),
    textMuted = Color(0xFF83838D),
    overlay = Color(0xFF14141A),
    cardRaisedTop = Color(0xFFFFFFFF),
    cardRaisedBottom = Color(0xFFEFEFF4),
    avatarTints = DarkAvatarTints,
    crateTints = crateTints(hue, isDark = false),
    )
}

/**
 * Ink or paper over an arbitrary tint, whichever the eye can actually read.
 *
 * A contrast comparison rather than a lightness threshold. The obvious `luminance() > 0.4`
 * test is unsafe precisely where it matters: every accent lands at 0.41–0.47, so a hue that
 * drifted a little darker would flip the whole tile to white text at about 2:1. Asking which
 * of the two is *actually* more legible cannot produce that failure, whatever tint it is
 * handed.
 */
fun readableOn(background: Color): Color =
    if (contrastRatio(background, TintInk) >= contrastRatio(background, TintPaper)) {
        TintInk
    } else {
        TintPaper
    }

/**
 * Six hex digits to an opaque [Color], or null if they are not six hex digits.
 *
 * For colours the *user* typed, which have already been through
 * [com.hamgar.soundvibe.domain.model.AccentHex] on the way in — this re-checks the length
 * anyway, because the shorthand that normaliser expands (`ABC`) would otherwise parse here as
 * a nearly black `0x000ABC` rather than fail.
 *
 * Always opaque. Alpha is carried by whatever is using the colour — the background dim gets
 * its from the scrim slider — so a colour that brought its own would apply it twice.
 */
fun colorFromHex(hex: String): Color? {
    val digits = hex.removePrefix("#")
    if (digits.length != 6) return null
    val parsed = digits.toLongOrNull(radix = 16) ?: return null
    return Color(0xFF000000L or parsed)
}

/** Not [SoundvibeColorScheme.textPrimary]: these sit on a tint, not on the page, so they must
 *  not invert with the scheme — a light tile needs dark text in either theme. */
val TintInk = Color(0xFF14141A)
val TintPaper = Color(0xFFF4F4F7)

/** WCAG contrast between two opaque colours. */
internal fun contrastRatio(a: Color, b: Color): Float {
    val first = a.luminance()
    val second = b.luminance()
    val lighter = maxOf(first, second)
    val darker = minOf(first, second)
    return (lighter + 0.05f) / (darker + 0.05f)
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
    val IsDark: Boolean @Composable @ReadOnlyComposable get() = LocalSoundvibeColors.current.isDark
    val Ink: Color @Composable @ReadOnlyComposable get() = LocalSoundvibeColors.current.ink
    val Page: Color @Composable @ReadOnlyComposable get() = LocalSoundvibeColors.current.page
    val PageElevated: Color
        @Composable @ReadOnlyComposable get() = LocalSoundvibeColors.current.pageElevated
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
