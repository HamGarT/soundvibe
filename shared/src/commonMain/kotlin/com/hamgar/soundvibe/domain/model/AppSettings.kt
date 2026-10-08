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
    /**
     * The colour behind the app, or null for the page's own ink.
     *
     * One setting with two jobs, because they are the same job: with a [backgroundImagePath]
     * set it is what [backgroundScrim] dims the photograph *toward*, and with no image it fills
     * the page under the ambient glow. Either way it answers "what colour is the background",
     * which is why it is not two preferences.
     *
     * Stored the same way as [customAccentHex] and parsed by the same [AccentHex] — six hex
     * digits, no `#`, no alpha. Alpha is [backgroundScrim]'s job and always was, so a colour
     * carrying its own would be a second strength control fighting the slider.
     *
     * Null is not the same as choosing black. The default follows whichever page is in force,
     * which is what makes the scrim slider run from the photograph to the app-with-no-image on
     * the light scheme as well as the dark one; a stored colour opts out and is used on both.
     *
     * **Only the page.** It deliberately does not become the scheme's ink: half the app reads
     * that as a *contrast* colour — the check in the playlist picker, the ring around an
     * avatar, text on an accent fill — and those would disappear against a page colour chosen
     * for its own sake.
     */
    val backgroundColorHex: String? = null,
    /** Seconds of overlap between tracks; `0` disables it. See [CROSSFADE_RANGE]. */
    val crossfadeSeconds: Int = 0,
    val gaplessPlayback: Boolean = true,
    val spinRecord: Boolean = true,
    /**
     * Where the film grain is laid — see [FilmGrainScope].
     *
     * Defaults to the loudest of the three, like [spinRecord] and for the same reason: it is
     * one of the things that makes the app feel like this app rather than a list of controls,
     * and the people who do not want it are the ones who go looking for the setting.
     */
    val filmGrain: FilmGrainScope = FilmGrainScope.EVERYWHERE,
    /**
     * How strong the grain is, as a percentage where **50 is the design's own weight**.
     *
     * Not 0..100 of some absolute maximum: the number the texture was tuned at sits in the
     * middle, so the slider runs from gone to twice as heavy with the intended look at its
     * centre. A scale whose default sat at one end would give the user a knob that only turns
     * one way.
     */
    val filmGrainStrength: Int = 50,
    /**
     * Whether a background photograph is frosted — blurred behind the app rather than shown
     * sharp. See `Modifier.frostedGlass`.
     *
     * Sits beside [filmGrain] because it is the same kind of preference and lands on the same
     * layer: what the app's background *is*, as opposed to anything drawn on top of it. Grain
     * needed three answers because it had a choice of surfaces to land on; this has one, so it
     * is a switch.
     *
     * **Only ever the photograph.** With no [backgroundImagePath] set the backdrop is a page
     * fill and the ambient glow, and blurring a smooth gradient returns the same gradient.
     * Nothing is broken there — there is simply nothing to frost.
     *
     * On by default, like [spinRecord] and [filmGrain]: it is part of what the app looks like
     * rather than an extra, and it also makes most photographs work as backgrounds on the first
     * try, which is the same argument [backgroundScrim] defaults low but not to zero for.
     *
     * Not every device honours it. Android below 12 cannot blur at all and quietly shows the
     * photograph sharp — the preference still stores true there, because it is a statement
     * about how the app should look and not a claim about the hardware. See
     * `isBackdropBlurSupported`.
     */
    val frostedGlass: Boolean = true,
    /**
     * How far out of focus it goes, as a percentage where **50 is the design's own weight** —
     * the same scale [filmGrainStrength] uses, and read the same way.
     *
     * Worth a dial rather than a constant because the right answer is the photograph's, not the
     * app's: a busy street scene wants far more of this than a flat gradient wallpaper does.
     */
    val frostedGlassStrength: Int = 50,
    /**
     * How each shelf of the Crates screen is laid out — see [ShelfViewMode] and
     * [ShelfGridStyle].
     *
     * Four fields rather than two, because the two shelves keep their own answers: a handful
     * of crates the user named reads well as a mosaic while a device's worth of albums is
     * often something to scan down by name, and the switch in the masthead sets only the shelf
     * under it.
     *
     * Stored preferences rather than screen state. They were view-model state to begin with,
     * which meant a layout chosen deliberately was gone by the next launch — and a choice that
     * does not survive the app closing is not a setting, it is a gesture.
     */
    val cratesViewMode: ShelfViewMode = ShelfViewMode.GRID,
    val cratesGridStyle: ShelfGridStyle = ShelfGridStyle.FLUSH,
    val albumsViewMode: ShelfViewMode = ShelfViewMode.GRID,
    val albumsGridStyle: ShelfGridStyle = ShelfGridStyle.FLUSH,
    val showUtilityRow: Boolean = true,
    /**
     * Whether voice messages and recordings appear in the library — see
     * [com.hamgar.soundvibe.data.mediasource.VoiceNoteDetector].
     *
     * Off by default, because that is what almost everybody wants: a week of WhatsApp voice
     * notes filed between the albums is the single worst thing a device scan does to a music
     * library. It is a preference rather than a fixed rule because the detection can only ever
     * be very good and never perfect — and because a few people genuinely do keep their
     * recordings here.
     */
    val includeVoiceNotes: Boolean = false,
    val sleepTimer: SleepTimer = SleepTimer.OFF,
    /**
     * The equaliser curve and its two effects — see [EqualizerSettings].
     *
     * A nested object rather than eight more fields here: it is edited by one screen, as one
     * thing, and its own invariants (a gain per band, a preset derived from the curve) belong
     * next to it rather than spread across this class.
     */
    val equalizer: EqualizerSettings = EqualizerSettings(),
    /**
     * Which of the two lyric catalogues is asked first — see [LyricsProviderOrder].
     *
     * The order matters only when both are worth asking: the first one that answers wins,
     * and the second is the fallback. Swapping it is for when one catalogue consistently
     * knows a listener's music better than the other.
     */
    val lyricsProviderOrder: LyricsProviderOrder = LyricsProviderOrder.LRCLIB_FIRST,
    /**
     * Whether a fetched document prefers the line-timed body when a provider offers both
     * timed and untimed words.
     *
     * On by default because timing is what the player highlights against — it is the whole
     * difference between lyrics that follow the track and lyrics that scroll. Off, the plain
     * text wins and the timing is dropped, which is what someone who only reads ahead wants.
     */
    val lyricsPreferSynced: Boolean = true,
    /**
     * Whether a fetch may replace lyrics that are already saved for a song.
     *
     * On by default: what is in the database was either typed by the user or accepted by
     * them, and neither should be silently overwritten because a catalogue was consulted
     * again. Off, a fetch may upgrade what is there — the one real case being untimed lines
     * gaining timing from a provider that has it.
     */
    val lyricsDontOverwrite: Boolean = true,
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
 * [shortLabel] is the same thing trimmed to fit four across a segmented control — the cells are
 * even widths, so the longest label sets what all four can hold.
 */
enum class DisplayFont(val displayName: String, val shortLabel: String) {
    BRICOLAGE("Bricolage Grotesque", "Bric"),
    ARCHIVO("Archivo", "Archivo"),
    HOST_GROTESK("Host Grotesk", "Host"),

    /**
     * The odd one out, and deliberately last: a bitmap face among three grotesques.
     *
     * It sets the app in something closer to a hardware readout than to a document, which is
     * the same instinct the fixed mono serves — so unlike the other three it is a *look*
     * rather than a shade of neutral. Kept in the same list anyway, because it answers the
     * same question the picker asks.
     */
    PIXELIFY("Pixelify Sans", "Pixel"),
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
