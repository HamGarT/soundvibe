package com.hamgar.soundvibe.domain.model

/**
 * User preferences.
 *
 * Deliberately free of any UI types — [AccentChoice] carries a name, not a colour, and the
 * mapping to an actual swatch lives in the design system. That keeps the domain independent
 * of Compose and lets the palette change without touching stored values.
 */
data class AppSettings(
    val recentInsights: List<String> = emptyList(),
    val themeMode: ThemeMode = ThemeMode.DARK,
    val accent: AccentChoice = AccentChoice.VIOLET,
    val customAccentHex: String? = null,
    val displayFont: DisplayFont = DisplayFont.BRICOLAGE,
    val glow: GlowLevel = GlowLevel.SOFT,
    val glowStyle: GlowStyle = GlowStyle.AURORA,
    val backgroundImagePath: String? = null,
    val backgroundScrim: Int = 30,
    val backgroundColorHex: String? = null,
    /** Seconds of overlap between tracks; `0` disables it. See [CROSSFADE_RANGE]. */
    val crossfadeSeconds: Int = 0,
    val gaplessPlayback: Boolean = true,
    val spinRecord: Boolean = true,
    val turntablePlayer: Boolean = false,
    val filmGrain: FilmGrainScope = FilmGrainScope.OFF,
    val filmGrainStrength: Int = 50,
    val frostedGlass: Boolean = true,
    val frostedGlassStrength: Int = 50,
    val cratesViewMode: ShelfViewMode = ShelfViewMode.GRID,
    val cratesGridStyle: ShelfGridStyle = ShelfGridStyle.FLUSH,
    val albumsViewMode: ShelfViewMode = ShelfViewMode.GRID,
    val albumsGridStyle: ShelfGridStyle = ShelfGridStyle.FLUSH,
    val showUtilityRow: Boolean = true,
    val includeVoiceNotes: Boolean = false,
    val sleepTimer: SleepTimer = SleepTimer.OFF,
    val equalizer: EqualizerSettings = EqualizerSettings(),
    val lyricsProviderOrder: LyricsProviderOrder = LyricsProviderOrder.LRCLIB_FIRST,
    val lyricsPreferSynced: Boolean = true,
    val lyricsDontOverwrite: Boolean = true,
    /** Optional Gemini API key. When set, AI features are enabled. */
    val geminiApiKey: String? = null,
    val insightRequestDay: Long = -1L,
    val insightRequestCount: Int = 0,
    val lastLaunchWasInsight: Boolean = false,
    val cachedInsight: String? = null,
    val lastInsightWasSpecial: Boolean = false,
    val lastInsightRecapWeek: Long? = null,
    val insightLanguage: InsightLanguage = InsightLanguage.ENGLISH,
    val insightRepeatHistory: InsightRepeatHistory = InsightRepeatHistory(),
) {
    companion object {
        val CROSSFADE_RANGE = 0..12
        val SCRIM_RANGE = 0..100
    }
}

enum class InsightLanguage(val label: String, val promptLanguage: String) {
    ENGLISH("English", "casual English"),
    SPANISH("Español", "casual Spanish"),
}

enum class ThemeMode { SYSTEM, LIGHT, DARK }
enum class DisplayFont(val displayName: String, val shortLabel: String) {
    BRICOLAGE("Bricolage Grotesque", "Bric"),
    INTER("Inter", "Inter"),
    HOST_GROTESK("Host Grotesk", "Host"),

    PIXELIFY("Pixelify Sans", "Pixel"),
}

/** How strongly the ambient glow is painted behind a screen. */
enum class GlowLevel { OFF, SOFT, VIVID }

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

/**
 * Which lyric catalogue is asked first when a song has none.
 *
 * [preferredId] is the [LyricsSource] that goes to the front of the queue; the other one
 * follows as the fallback, so both entries name a complete strategy rather than a half
 * choice — there is no configuration in which the second catalogue is not asked at all.
 *
 * [label] is what the settings picker shows: the order is the choice, so the label says so.
 *
 * Stored as the enum name by the settings layer; the id inside it is what actually matches
 * a provider, and it never changes.
 */
enum class LyricsProviderOrder(val preferredId: String, val label: String) {
    /** LRCLIB first — the open catalogue keyed by title and artist; SimpMusic on a miss. */
    LRCLIB_FIRST(LyricsSource.LRCLIB, "LRCLIB first"),

    /** SimpMusic first — the catalogue keyed by video id; LRCLIB on a miss. */
    SIMPMUSIC_FIRST(LyricsSource.SIMPMUSIC, "SimpMusic first"),
}
