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

    /**
     * One crate's contents, pushed over [Playlists].
     *
     * The only route carrying an argument, and the reason [Route] is an interface rather than
     * an enum. It holds the id, not the [com.hamgar.soundvibe.domain.model.Playlist] — a route
     * is a *reference* to a destination, and a snapshot of the crate taken at navigation time
     * would go stale the moment a track was added to it.
     */
    data class PlaylistDetail(val playlistId: String) : Route
    data object TopSongs : Route
    data object Friends : Route
    data object Settings : Route

    /** Pushed over [Settings]. A route rather than a sheet because it is a full page with its
     *  own header, and because it is where a live theme change is judged — a sheet would
     *  cover the page whose colours are being changed. */
    data object AdvancedAppearance : Route

    /** Reached from the Lyrics tab. Owns the transport while open, so it is a route rather
     *  than a sheet over the player — see LyricsEditorScreen. */
    data object LyricsEditor : Route
}

/** The three tabs inside [Route.NowPlaying]. */
enum class NowPlayingTab { LIBRARY, SONG, LYRICS }
