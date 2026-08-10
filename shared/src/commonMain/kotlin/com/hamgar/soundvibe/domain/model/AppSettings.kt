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
    val displayFont: DisplayFont = DisplayFont.BRICOLAGE,
    val glow: GlowLevel = GlowLevel.SOFT,
    val glowStyle: GlowStyle = GlowStyle.SOLID,
    /** Seconds of overlap between tracks; `0` disables it. See [CROSSFADE_RANGE]. */
    val crossfadeSeconds: Int = 0,
    val gaplessPlayback: Boolean = true,
    val spinRecord: Boolean = true,
    val showUtilityRow: Boolean = true,
    val sleepTimer: SleepTimer = SleepTimer.OFF,
) {
    companion object {
        val CROSSFADE_RANGE = 0..12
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
