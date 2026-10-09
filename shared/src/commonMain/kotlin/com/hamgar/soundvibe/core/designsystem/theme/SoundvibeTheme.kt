package com.hamgar.soundvibe.core.designsystem.theme

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.dp
import com.hamgar.soundvibe.domain.model.AccentChoice
import com.hamgar.soundvibe.domain.model.DisplayFont
import com.hamgar.soundvibe.core.designsystem.component.FilmGrainSettings
import com.hamgar.soundvibe.core.designsystem.component.LocalFilmGrain
import com.hamgar.soundvibe.core.designsystem.component.isBackdropBlurSupported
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

    CompositionLocalProvider(
        LocalSoundvibeColors provides colors,
        LocalFilmGrain provides filmGrain,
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
 * wash paints a fully opaque elliptical cap that only *then* begins to dissolve, and the eye
 * finds its rim immediately: a semicircle sitting on the page rather than light diffusing into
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

        val fade = (1f - t) * (1f - t)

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
 * Where the light hangs, as a fraction of the page: just past the edge, so the source itself
 * is off-screen and only its falloff is on the page.
 */
private const val GlowCenterY = -0.04f

/**
 * How far the diffusion reaches, as fractions of the page. Wider than the screen horizontally
 * so the wash spans the full width and dims toward the corners rather than stopping in mid-air.
 *
 * Generous next to the design's literal `110% 70%`, and deliberately so: those figures
 * describe a gradient that stays opaque for its first half, whereas this one starts fading at
 * the centre, so the same *visible* extent needs more geometry to fall away across. In
 * practice the wash is spent around 40% down the page, with everything past roughly 30%
 * already a faint shoulder.
 */
private const val GlowRadiusX = 1.40f
private const val GlowRadiusY = 0.55f

/**
 * Which edge the wash hangs off.
 *
 * The two are mirror images — same ellipse, same stops, same off-screen centre — so the light
 * reads as coming from beyond that edge rather than as a shape drawn on the page.
 */
enum class GlowAnchor { TOP, BOTTOM }

/**
 * How far the coloured wash is blurred past the gradient that shapes it.
 *
 * The gradient alone is already smooth — it draws no edge to find — but it is bright enough at
 * the crest to read as a drawn ellipse rather than as light. Blurring the whole layer spreads
 * that crest out, so what reaches the page is a cloud with no discernible shape. The wash spans
 * a whole screen, so the radius has to be large for the difference to register: below about
 * 48dp the crest keeps a visible rim, and around twice that the ellipse silhouette still reads.
 */
private val GlowBlurRadius = 200.dp

/**
 * The ambient wash behind the top (or bottom) of a page.
 *
 * A broad ellipse centred just *above* the anchoring edge, so the page catches the lower half of
 * a light source that is itself off-screen — and one whose brightness falls away from that
 * centre continuously, so it diffuses into the page instead of terminating in an edge.
 * Intensity scales the vertical radius as well as the colour: scaling only the colour leaves the
 * levels looking like one glow at different opacities rather than a larger light.
 *
 * The wash is drawn as a leaf of its own and blurred, rather than as a draw-behind on the page
 * it lights. `Modifier.blur` diffuses everything *after* it in the chain, so laid on a page that
 * holds the whole app it would blur the app too; a dedicated layer means only the wash is
 * softened. Keeping the page fill off that layer matters for the same reason — a full-screen
 * fill would blur its own edges inward and darken a vignette around the frame.
 *
 * Applied once at the app root, behind a transparent Scaffold, so it stays put while content
 * scrolls under it. Screens that paint their own background lay their own copy over it.
 */
@Composable
fun AmbientGlow(
    level: GlowLevel = GlowLevel.SOFT,
    anchor: GlowAnchor = GlowAnchor.TOP,
    style: GlowStyle = GlowStyle.SOLID,
    modifier: Modifier = Modifier,
) {
    val colors = LocalSoundvibeColors.current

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
    val radiusY = (GlowRadiusY * sqrt(strength)).coerceAtMost(0.8f)
    val centerY = GlowCenterY

    Box(
        modifier = modifier
            .fillMaxSize()
            // A no-op below Android 12: the hardware there cannot blur, so the wash keeps its
            // unsoftened shape rather than a layer that would produce the same pixels.
            .then(
                if (isBackdropBlurSupported) {
                    Modifier.blur(GlowBlurRadius, edgeTreatment = BlurredEdgeTreatment.Rectangle)
                } else {
                    Modifier
                },
            )
            .ellipticalRadialGradient(
                stops = stops,
                centerXFraction = 0.50f,
                // Mirroring the centre through the page is the whole difference between the two
                // anchors — a negative fraction sits above the top edge, `1 - it` the same
                // distance below the bottom one.
                centerYFraction = if (anchor == GlowAnchor.TOP) centerY else 1f - centerY,
                radiusXFraction = GlowRadiusX,
                radiusYFraction = radiusY,
            ),
    )
}

/**
 * A CSS `radial-gradient(<rx> <ry> at <x> <y>, …)`, with every measurement a fraction of the
 * node.
 *
 * `Brush.radialGradient` is strictly circular, so the ellipse is drawn as a circle of the
 * horizontal radius and then scaled vertically about its own centre. The rectangle it fills
 * is the node's bounds mapped back through that same scale, so it still covers the node once
 * the transform stretches it.
 */
private fun Modifier.ellipticalRadialGradient(
    stops: Array<Pair<Float, Color>>,
    centerXFraction: Float,
    centerYFraction: Float,
    radiusXFraction: Float,
    radiusYFraction: Float,
): Modifier = drawWithCache {
    val radiusX = size.width * radiusXFraction
    val radiusY = size.height * radiusYFraction
    if (radiusX <= 0f || radiusY <= 0f) return@drawWithCache onDrawBehind {}

    val center = Offset(size.width * centerXFraction, size.height * centerYFraction)
    val yScale = radiusY / radiusX
    val brush = Brush.radialGradient(colorStops = stops, center = center, radius = radiusX)

    val top = center.y + (0f - center.y) / yScale
    val bottom = center.y + (size.height - center.y) / yScale
    val fill = Size(size.width, bottom - top)

    onDrawBehind {
        scale(scaleX = 1f, scaleY = yScale, pivot = center) {
            drawRect(brush = brush, topLeft = Offset(0f, top), size = fill)
        }
    }
}

/* ── Ambient pool ─────────────────────────────────────────────────────────── */

