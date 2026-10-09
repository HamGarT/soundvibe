package com.hamgar.soundvibe.core.designsystem.theme

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.hamgar.soundvibe.domain.model.AccentChoice
import com.hamgar.soundvibe.domain.model.DisplayFont
import com.hamgar.soundvibe.core.designsystem.component.FilmGrainSettings
import com.hamgar.soundvibe.core.designsystem.component.LocalFilmGrain
import com.hamgar.soundvibe.domain.model.GlowLevel
import com.hamgar.soundvibe.domain.model.GlowStyle
import com.hamgar.soundvibe.domain.model.ThemeMode
import kotlin.math.sqrt

/**
 * The app theme.
 *
 * Takes the user's appearance preferences as parameters rather than reading them from a
 * repository, so the design system stays independent of the domain and of Koin — `App`
 * resolves the settings and passes them down.
 */
@Composable
fun SoundvibeTheme(
    accent: AccentChoice = AccentChoice.VIOLET,
    customAccentHex: String? = null,
    themeMode: ThemeMode = ThemeMode.DARK,
    displayFont: DisplayFont = DisplayFont.BRICOLAGE,
    /**
     * A hand-entered page colour, or null for the scheme's own.
     *
     * Applied here rather than at the app root so that every surface meaning "the page" follows
     * it from one place — the root, the lifted pages Settings and Advanced paint for
     * themselves, the fill a background photograph dims toward. Painted at the root instead, a
     * screen with its own background would go on covering it.
     *
     * It replaces [SoundvibeColorScheme.page] only, never [SoundvibeColorScheme.ink]: half the
     * app reads ink as a *contrast* colour, and those marks would vanish into a page colour
     * chosen for its own sake.
     */
    pageColorHex: String? = null,
    /**
     * The film grain in force — see [FilmGrainSettings].
     *
     * Provided from here because one of the three answers is drawn by the scrim, eight screens
     * deep, by components that are handed a visibility flag and a dismiss callback and know
     * nothing else about the app. This is already the place where an appearance preference
     * becomes something the tree can read.
     */
    filmGrain: FilmGrainSettings = FilmGrainSettings(),
    content: @Composable () -> Unit,
) {
    val dark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    // Remembered separately from the scheme: resolving a custom accent runs two binary
    // searches (the contrast guard, and the gamut mapping inside it) whose answer does not
    // depend on which scheme is being built.
    val spec = remember(accent, customAccentHex) { resolveAccent(accent, customAccentHex) }
    val colors = remember(dark, spec, pageColorHex) {
        val base = if (dark) soundvibeDarkColors(spec) else soundvibeLightColors(spec)
        val page = pageColorHex?.let(::colorFromHex) ?: return@remember base
        base.copy(
            page = page,
            // The lift is applied to the chosen colour rather than kept as the scheme's, so a
            // lifted page stays a step above *its own* page instead of jumping to the theme's.
            // Toward the overlay — white on dark, near-black on light — so it lifts in the
            // direction the scheme considers "up" whatever colour it is handed.
            pageElevated = lerp(page, base.overlay, PageLiftFraction),
        )
    }

    val glowBackdrop = remember { GlowBackdropState() }

    CompositionLocalProvider(
        LocalSoundvibeColors provides colors,
        LocalFilmGrain provides filmGrain,
        LocalGlowBackdrop provides glowBackdrop,
    ) {
        MaterialTheme(
            colorScheme = colors.toMaterialScheme(),
            typography = soundvibeTypography(displayFont),
            content = content,
        )
    }
}

/** Most components read [SoundvibeColors]; this keeps the Material slots in step for the
 *  ones that use `MaterialTheme.colorScheme` directly. */
private fun SoundvibeColorScheme.toMaterialScheme() = if (isDark) {
    darkColorScheme(
        primary = accent,
        onPrimary = ink,
        primaryContainer = accentContainer,
        onPrimaryContainer = textPrimary,
        background = ink,
        onBackground = textPrimary,
        surface = surface,
        onSurface = textPrimary,
        surfaceVariant = surfaceElevated,
        onSurfaceVariant = textSecondary,
        secondaryContainer = surfaceElevated,
        onSecondaryContainer = textPrimary,
        outline = hairline,
        outlineVariant = hairline,
    )
} else {
    lightColorScheme(
        primary = accent,
        onPrimary = Color.White,
        primaryContainer = accentContainer,
        onPrimaryContainer = textPrimary,
        background = ink,
        onBackground = textPrimary,
        surface = surface,
        onSurface = textPrimary,
        surfaceVariant = surfaceElevated,
        onSurfaceVariant = textSecondary,
        secondaryContainer = surfaceElevated,
        onSecondaryContainer = textPrimary,
        outline = hairline,
        outlineVariant = hairline,
    )
}

/* ── Ambient glow ─────────────────────────────────────────────────────────── */

/**
 * How hard each [GlowLevel] paints — the `glowScale` lookup in the design.
 *
 * [GlowLevel.OFF] short-circuits rather than being passed through as 0. A zero multiplier is
 * *achromatic*, not absent: it would still paint a grey wash across the top of the page.
 */
private fun GlowLevel.intensity(): Float = when (this) {
    GlowLevel.OFF -> 0f
    GlowLevel.SOFT -> 1f
    // 1.6, measured off the design: on the three hues that stay inside the sRGB gamut the
    // sampled chroma goes 0.0824 → 0.132, and all three agree to three decimals.
    GlowLevel.VIVID -> 1.6f
}

/**
 * The wash's stops at a given [strength], generated at the accent's hue.
 *
 * Intensity multiplies **chroma only** — lightness is identical at every level, so turning
 * the glow up deepens it rather than brightening it. Scaling lightness too washes the top of
 * the screen out.
 *
 * The stops are built without gamut mapping, so chroma driven past what sRGB can hold clamps
 * its channels instead of being reduced. That clamping is the effect, not a defect: at high
 * chroma a yellow loses its blue and swings to burnt orange, a green loses its red and turns
 * a deep bottle green — the hues that stay inside the gamut keep their hue exactly, the ones
 * that do not visibly bend. Reducing chroma to stay in gamut would keep every hue politely in
 * place and leave the levels looking like one colour at different opacities.
 *
 * The ray is **sampled** into [GlowStopCount] stops rather than handed over as three. CSS
 * interpolates a gradient whose stops are written in `oklch()` through Oklab, where lightness
 * and chroma move linearly; Compose hands its stops to Skia, which interpolates in sRGB and
 * bows away from that path. Walking the Oklab line ourselves and emitting the samples
 * reproduces it — consecutive samples are close enough that sRGB interpolation between them
 * is indistinguishable, and it leaves room for the alpha curve below.
 *
 * **Opacity falls from the very centre**, which is what stops this reading as a shape. Held
 * flat for the first half of the ray — the literal reading of the design's stop list — the
 * wash paints a fully opaque band across the edge that only *then* begins to dissolve, and the
 * eye finds its rim immediately: a strip sitting on the page rather than light diffusing into
 * it. CSS gets away with the flat top because its mid colour is within a whisker of the page
 * behind it; here it is several times lighter than the ink, so the cap is plainly visible.
 * `(1-t)²` decays immediately and lands on zero with zero slope, giving a bright core, a long
 * soft shoulder, and no discernible edge anywhere.
 */
private fun SoundvibeColorScheme.glowStops(
    strength: Float,
    aurora: Float,
    hueOffset: Float,
): Array<Pair<Float, Color>> {
    val crestL = if (isDark) GlowCrestLightness else LightGlowCrestLightness
    val crestC = if (isDark) GlowCrestChroma else LightGlowCrestChroma
    val midL = if (isDark) GlowMidLightness else LightGlowMidLightness
    val midC = if (isDark) GlowMidChroma else LightGlowMidChroma

    return Array(GlowStopCount) { index ->
        val t = index / (GlowStopCount - 1f)

        // Colour still travels crest → mid over the design's first 48%, then holds; only the
        // opacity keeps moving after that.
        val shift = (t / GlowMidPosition).coerceAtMost(1f)
        val lightness = crestL + (midL - crestL) * shift

        // Aurora rotates the hue outward from the core and lifts chroma so the drift is
        // visible at all. The rotation is proportional to t, so the bright centre stays on the
        // accent and only the spread fans into neighbouring colours — a wash that changed hue
        // at the core would read as the wrong accent rather than as an effect.
        val chroma = (crestC + (midC - crestC) * shift) *
            strength * glowChromaScale * (1f + AuroraChromaLift * aurora)
        // hueOffset turns the whole wash over time under DRIFT; the sweep term fans it across
        // the ray. Both are plain additions in degrees, and oklch() takes hue modulo the
        // circle, so neither needs wrapping here.
        val hue = accentHue + hueOffset + AuroraHueSweep * aurora * t

        val fade = (1f - t) * (1f - t) * GlowWashAlpha

        t to oklch(lightness, chroma, hue, alpha = fade, gamutMap = false)
    }
}

/**
 * How far a chosen page colour is lifted for the pages the design raises slightly.
 *
 * Matched by eye to the scheme's own step, black to `#121216`, which is about this much of the
 * way toward white.
 */
private const val PageLiftFraction = 0.07f

/** Where the design's second stop sits along the ray — where the colour stops travelling. */
private const val GlowMidPosition = 0.48f

/** Samples along the ray. Enough that a slow falloff over a large area never bands. */
private const val GlowStopCount = 20

/**
 * Overall opacity of the wash, 0..1, on top of the falloff that shapes it.
 *
 * The stops already fall from full opacity at the crest, which is why the light diffuses rather
 * than ending in an edge. This thins the whole thing on top of that: the crest lands on the page
 * mixed with some of the page colour beneath instead of painting at full strength, so the top of
 * the screen opens on a hint of the accent rather than a saturated band. Lower is lighter.
 */
private const val GlowWashAlpha = 0.62f

/**
 * Degrees of hue the wash rotates through at full [GlowStyle.AURORA].
 *
 * Large, because the outer stops are nearly transparent and contribute almost nothing — only
 * the inner half of the sweep is ever really seen, so a modest number reads as no change at
 * all.
 */
private const val AuroraHueSweep = 160f

/** Extra chroma under aurora. Without it the fanned hues stay too pale to tell apart. */
private const val AuroraChromaLift = 0.5f

/** How long a change of glow level or style takes to settle. */
private const val GlowTransitionMillis = 650

/**
 * One full trip around the hue circle under [GlowStyle.DRIFT].
 *
 * Half a minute, because the brief is lights that *change* rather than lights that blink. At
 * this rate the hue moves about twelve degrees a second — never a visible step, but glance
 * away and back and the room is a different colour.
 */
private const val GlowDriftCycleMillis = 30_000

/**
 * The continuously turning hue offset behind [GlowStyle.DRIFT].
 *
 * Called only while the drift is actually on screen. An infinite transition recomposes its
 * reader every frame for as long as it exists, so creating one unconditionally would keep the
 * whole app redrawing its background forever even with the effect switched off.
 */
@Composable
private fun glowDriftRotation(): Float {
    val transition = rememberInfiniteTransition(label = "glow-drift")
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(GlowDriftCycleMillis, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "glow-drift-hue",
    )
    return rotation
}

/**
 * How far the wash reaches before it has fully dissolved into the page colour, as a fraction of
 * the page height.
 *
 * The light hangs off-screen past the anchoring edge, so the brightest colour sits on that edge
 * and everything below it is falloff. Spending it a little past halfway keeps it an atmosphere
 * of the top rather than a tint over the whole page — content lands on the plain page colour
 * with room to spare.
 */
private const val GlowFadeExtent = 0.62f

/**
 * Which edge the wash hangs off.
 *
 * The two are mirror images — the same stops reflected through the page — so the light reads as
 * coming from beyond that edge rather than as a band laid across the page.
 */
enum class GlowAnchor { TOP, BOTTOM }

/**
 * How far the page-coloured veil over the anchoring edge reaches, as a fraction of the page
 * height, and how strong it is at the edge itself.
 *
 * The wash is brightest exactly on the edge, which is where the status bar and the back button
 * sit; without a veil their glyphs land on the lightest part of the screen. Grading page colour
 * into the very top keeps them legible and takes the harshest edge off the crest, and fading it
 * out within [GlowVeilExtent] keeps it from visibly dulling the wash below. Half the strength at
 * the midpoint gives the shoulder a softer knee than a straight ramp edge → transparent would.
 */
private const val GlowVeilExtent = 0.24f
private const val GlowVeilAlpha = 0.60f

/**
 * How far a page must scroll from its top before the wash has fully receded to black.
 *
 * A short way — about two centimetres — so the light is gone as a list gets moving, but not so
 * soon that a stray nudge takes it out. Scrolling is continuous, so the wash fades across this
 * distance rather than switching the moment the page moves at all.
 */
private val GlowBlackenDistance = 228.dp

/** How long the wash takes to ease toward its target as the scroll position changes. */
private const val GlowBlackenMillis = 520

/**
 * How far the current page has scrolled from its top, in pixels.
 *
 * The ambient wash recedes to black as a page moves away from its top and comes back when it
 * returns. One state serves the whole app: a [NestedScrollConnection] hung at the root receives
 * the deltas of every scrollable inside it, so no screen has to know the glow exists, let alone
 * hand over its own list state.
 *
 * The deltas are accumulated into a distance rather than boiled down to a direction, so the wash
 * fades across the first [GlowBlackenDistance] of travel instead of vanishing on the first pixel.
 * Screens that keep their scroll across a pop restore it without a delta, so the app resets the
 * state on every navigation instead.
 */
@Stable
class GlowBackdropState {
    /**
     * Distance the page has been scrolled from its top, in pixels. Read where density is known
     * and normalised against [GlowBlackenDistance]; not itself the 0..1 the wash wants.
     */
    var travel by mutableFloatStateOf(0f)
        private set

    /** Hung on the app root; see the class note for how the distance is built from deltas. */
    val connection: NestedScrollConnection = object : NestedScrollConnection {
        override fun onPostScroll(
            consumed: Offset,
            available: Offset,
            source: NestedScrollSource,
        ): Offset {
            when {
                // Content pushed up: the page moved down its list, away from the top.
                consumed.y < 0f -> travel -= consumed.y
                // Dragged back toward the top: give the ground back, down to zero.
                consumed.y > 0f -> travel = (travel - consumed.y).coerceAtLeast(0f)
                // A downward drag the page could not take: it is at its top, so no travel.
                available.y > 0f -> travel = 0f
            }
            return Offset.Zero
        }
    }

    /** Back to the top — called on navigation, where no scroll is dispatched to say so. */
    fun reset() {
        travel = 0f
    }
}

/**
 * The app's one [GlowBackdropState], provided by [SoundvibeTheme] and driven from the app root.
 */
val LocalGlowBackdrop = staticCompositionLocalOf { GlowBackdropState() }

/**
 * The ambient wash behind the top (or bottom) of a page.
 *
 * A full-width field of the accent's colour that hangs off the anchoring edge and dissolves
 * into the page colour a little past halfway down. Unlike a glow drawn as an ellipse, the colour
 * is the same across the width, which is what keeps it reading as atmosphere lit from beyond the
 * edge rather than as a shape sitting on the page. Intensity lengthens the falloff as well as
 * deepening the colour, so a stronger level is a taller light rather than the same one dimmed.
 *
 * The wash fades to transparent rather than to an explicit page colour, so whatever fills the
 * page behind it shows through: the app root's page fill, or a screen's own gradient.
 *
 * When the page it lights is scrolled, the wash is graded to black over it — see
 * [GlowBackdropState] — and faded back when the page returns to its top, so a list reads against
 * plain black once it is genuinely moving and against the accent while it is still near its top.
 * That response is opt-in per call via [reactsToScroll]: only a page whose content is meant to
 * read over the bare page wants it, so the wash simply stays put on the rest.
 *
 * Applied once at the app root, behind a transparent Scaffold, so it stays put while content
 * scrolls under it. Screens that paint their own background lay their own copy over it.
 */
@Composable
fun AmbientGlow(
    level: GlowLevel = GlowLevel.SOFT,
    anchor: GlowAnchor = GlowAnchor.TOP,
    style: GlowStyle = GlowStyle.SOLID,
    reactsToScroll: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val colors = LocalSoundvibeColors.current
    val backdrop = LocalGlowBackdrop.current

    // Animated, so changing either setting eases the light instead of cutting to it. Every call
    // is unconditional — the early return below happens after them, since a composable may not
    // be called from inside a branch that changes between compositions.
    val spec = tween<Float>(GlowTransitionMillis, easing = FastOutSlowInEasing)
    val strength by animateFloatAsState(
        targetValue = level.intensity(),
        animationSpec = spec,
        label = "glow-strength",
    )
    // DRIFT fans as well as turns, so anything but SOLID gets the outward sweep.
    val aurora by animateFloatAsState(
        targetValue = if (style == GlowStyle.SOLID) 0f else 1f,
        animationSpec = spec,
        label = "glow-aurora",
    )
    val drift by animateFloatAsState(
        targetValue = if (style == GlowStyle.DRIFT) 1f else 0f,
        animationSpec = spec,
        label = "glow-drift-amount",
    )
    // Read from the root scroll state, so a page fades the wash to black across its first
    // [GlowBlackenDistance] of travel and brings the colour back as it returns to the top. Its own
    // spec: this follows a gesture rather than a settings change and eases rather than tracking
    // the finger exactly, so a stray nudge does not flicker the light. Only where the caller asks
    // for it — see [reactsToScroll] — so the wash holds steady on every other screen.
    val fadeDistancePx = with(LocalDensity.current) { GlowBlackenDistance.toPx() }
    val blacken by animateFloatAsState(
        targetValue = if (reactsToScroll) {
            (backdrop.travel / fadeDistancePx).coerceIn(0f, 1f)
        } else {
            0f
        },
        animationSpec = tween(GlowBlackenMillis, easing = FastOutSlowInEasing),
        label = "glow-blacken",
    )

    // Conditional so the infinite animation exists only while it is wanted — the check is on
    // the *animated* amount, not the setting, so switching drift off eases the rotation out
    // instead of snapping the hue back to the accent.
    val hueOffset = if (drift > 0.001f) glowDriftRotation() * drift else 0f

    // Not `== 0f`: only a settled OFF should skip the gradient. Mid-animation the strength is a
    // small non-zero number and the wash still has to be drawn, or turning the glow off would
    // snap rather than fade.
    if (strength <= 0.001f) return

    // Deliberately not remembered: both inputs change every frame while the transition runs, and
    // building the stops is arithmetic on 20 samples with no gamut search behind it.
    val stops = colors.glowStops(strength, aurora, hueOffset)

    // The ray is spent over [GlowFadeExtent] of the page, stretched by the level so a stronger
    // glow reaches further down as well as deeper in colour — scaling only the colour would look
    // like one light at different opacities rather than a larger one. Everything past `reach` is
    // left to the page.
    val reach = (GlowFadeExtent * sqrt(strength)).coerceAtMost(1f)
    val wash = Array(stops.size) { index ->
        val (position, color) = stops[index]
        position * reach to color
    }

    // Page colour bled into the very edge so the status bar and back button stay legible over
    // the brightest part of the wash, and the crest does not land at full strength on the first
    // pixel. Half strength at the midpoint softens the shoulder; the tail fades to nothing so it
    // never dulls the colour below the edge. See [GlowVeilAlpha].
    val veil = arrayOf(
        0f to colors.page.copy(alpha = GlowVeilAlpha),
        GlowVeilExtent * 0.5f to colors.page.copy(alpha = GlowVeilAlpha * 0.5f),
        GlowVeilExtent to Color.Transparent,
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(verticalWash(anchor, wash))
            .background(verticalWash(anchor, veil))
            // The scroll response: page colour laid over the whole wash, brought in as the page
            // leaves its top. The page's own colour rather than black, so the wash recedes to
            // whatever the page is — black in the dark, the page's pale tint in light. Transparent
            // while still, so it costs nothing when the page is at rest — the draw is there either
            // way, but it paints nothing visible.
            .background(colors.page.copy(alpha = blacken)),
    )
}

/**
 * Orients a stop list running edge → page for the anchor and turns it into a vertical brush.
 *
 * The bottom anchor is the top one reflected through the page, so the positions are mirrored and
 * the list re-sorted rather than the gradient being built twice. Every position stays inside
 * `0f..1f` either way, so the reflection never leaves the node.
 */
private fun verticalWash(
    anchor: GlowAnchor,
    stops: Array<Pair<Float, Color>>,
): Brush {
    val oriented = if (anchor == GlowAnchor.TOP) {
        stops
    } else {
        Array(stops.size) { index ->
            val (position, color) = stops[stops.size - 1 - index]
            1f - position to color
        }
    }
    return Brush.verticalGradient(*oriented)
}

/* ── Ambient pool ─────────────────────────────────────────────────────────── */

