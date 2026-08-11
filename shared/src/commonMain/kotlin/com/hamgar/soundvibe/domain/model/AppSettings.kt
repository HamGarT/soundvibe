package com.hamgar.soundvibe.domain.model

/**
 * User preferences.
 *
 * Deliberately free of any UI types — [AccentChoice] carries a name, not a colour, and the
 * mapping to an actual swatch lives in the design system. That keeps the domain independent
 * of Compose and lets the palette change without touching stored values.
 */
data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val accent: AccentChoice = AccentChoice.VIOLET,
    /**
     * A hand-entered accent that overrides [accent] when present — see [AccentHex] for the
     * stored form.
     *
     * Kept *alongside* the preset rather than replacing it, so clearing the custom colour
     * returns to whichever swatch was last chosen instead of to the app default. The two are
     * one setting to the user and two fields here because only the preset can be represented
     * as a swatch in the picker.
     */
    val customAccentHex: String? = null,
    val displayFont: DisplayFont = DisplayFont.BRICOLAGE,
    val glow: GlowLevel = GlowLevel.SOFT,
    val glowStyle: GlowStyle = GlowStyle.SOLID,
    /**
     * Absolute path to a background image inside the app's own storage, or null for the
     * plain page.
     *
     * A copy the app owns rather than the URI the picker handed back: a `content://` grant is
     * revoked when the process dies or the user edits the photo, which would leave the
     * background silently blank on the next launch.
     *
     * While this is set the ambient glow is not painted — a wash designed to diffuse into
     * flat ink reads as a stain over a photograph. See `App`.
     */
    val backgroundImagePath: String? = null,
    /**
     * How far the background image is dimmed toward the page colour, as a percentage.
     *
     * The dial between the two things a background can be: 0 is the photograph untouched,
     * 100 is indistinguishable from no image at all. It defaults low but not to zero —
     * almost every photograph has a blown-out region somewhere, and a little dimming is what
     * makes most images work on the first try rather than the fifth.
     */
    val backgroundScrim: Int = 30,
    /** Seconds of overlap between tracks; `0` disables it. See [CROSSFADE_RANGE]. */
    val crossfadeSeconds: Int = 0,
    val gaplessPlayback: Boolean = true,
    val spinRecord: Boolean = true,
    val showUtilityRow: Boolean = true,
    val sleepTimer: SleepTimer = SleepTimer.OFF,
) {
    companion object {
        val CROSSFADE_RANGE = 0..12
        val SCRIM_RANGE = 0..100
    }
}

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/**
 * The face the app sets headlines, track titles and body copy in.
 *
 * **Only the display face is a choice.** The mono face — every wide-tracked uppercase label,
 * "NOW SPINNING", "18 TRACKS", the track durations — is fixed. Those labels read as panel
 * lettering because the advance width is even and the tracking is wide, and a proportional
 * face substituted there would take the hardware feel of the whole design with it. So this
 * enum names display faces only; see
 * [com.hamgar.soundvibe.core.designsystem.theme.jetBrainsMonoFamily].
 *
 * [displayName] is what the settings picker shows and is deliberately not the file name.
 * [shortLabel] is the same thing trimmed to fit three across a segmented control.
 */
enum class DisplayFont(val displayName: String, val shortLabel: String) {
    BRICOLAGE("Bricolage Grotesque", "Bricolage"),
    ARCHIVO("Archivo", "Archivo"),
    HOST_GROTESK("Host Grotesk", "Host"),
}

/** How strongly the ambient glow is painted behind a screen. */
enum class GlowLevel { OFF, SOFT, VIVID }

/**
 * The behaviour of the ambient glow's colour.
 *
 * - [SOLID] keeps the whole wash on the accent's hue.
 * - [AURORA] rotates the hue as the wash spreads *outward*, so the light fans through
 *   neighbouring colours. Still a fixed image — the accent owns the bright core and the fan
 *   only shows further out.
 * - [DRIFT] additionally rotates the whole wash *over time*, cycling slowly through the hue
 *   circle. Stage lighting that changes rather than one that flashes: the cycle is long
 *   enough that no single step is visible, only that the room is a different colour than it
 *   was a moment ago.
 */
enum class GlowStyle { SOLID, AURORA, DRIFT }

/**
 * The accent palette, in the order the swatches are shown.
 *
 * Every one is `oklch(0.76 0.13 H)` — the same lightness and chroma, differing only in hue,
 * which is what keeps them reading as one set rather than six unrelated colours. The hue is
 * recorded here because it, not the sRGB value, is the source of truth; see
 * [com.hamgar.soundvibe.core.designsystem.theme.accentColor].
 */
enum class AccentChoice(val displayName: String, val hue: Int) {
    MINT("Mint", 152),
    EMBER("Ember", 25),
    ACID("Acid", 85),
    VIOLET("Violet", 265),
    ROSE("Rose", 330),
    COBALT("Cobalt", 230),
}

/** [minutes] is null for [OFF] — nothing is scheduled rather than a timer of length zero. */
enum class SleepTimer(val label: String, val minutes: Int?) {
    OFF("Off", null),
    M15("15m", 15),
    M30("30m", 30),
    M60("60m", 60),
}
