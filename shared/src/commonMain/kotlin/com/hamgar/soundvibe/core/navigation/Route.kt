package com.hamgar.soundvibe.core.navigation

/**
 * Top-level destinations. Kept as a small hand-rolled back stack in [com.hamgar.soundvibe.App]
 * rather than Compose Multiplatform Navigation — revisit once deep links or multi-level
 * back stacks are needed (see docs/ARCHITECTURE.md).
 *
 * Queue is deliberately absent: it is a transient sheet over [NowPlaying], not a
 * destination of its own, so it is UI state rather than a route.
 */
sealed interface Route {
    data object Home : Route
    data object NowPlaying : Route
    data object Songs : Route
    data object Playlists : Route
    data object TopSongs : Route
    data object Friends : Route
    data object Settings : Route

    /** Reached from the Lyrics tab. Owns the transport while open, so it is a route rather
     *  than a sheet over the player — see LyricsEditorScreen. */
    data object LyricsEditor : Route
}

/** The three tabs inside [Route.NowPlaying]. */
enum class NowPlayingTab { LIBRARY, SONG, LYRICS }
