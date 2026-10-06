package com.hamgar.soundvibe.core.navigation

/**
 * Destinations. Kept as a small hand-rolled back stack in [com.hamgar.soundvibe.App] rather than
 * Compose Multiplatform Navigation — revisit once deep links or state surviving process death are
 * needed (see docs/ARCHITECTURE.md).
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

    /**
     * One album's tracks, pushed over the Albums shelf of [Playlists].
     *
     * [albumId] is the grouping key `ObserveAlbumsUseCase` derived, not a row id — albums are
     * computed from the song list and there is nothing to store one in. It is therefore stable
     * only for as long as the tags are: rename an album's tag and this route stops resolving,
     * which the screen handles the same way a deleted crate is handled — by popping.
     */
    data class AlbumDetail(val albumId: String) : Route
    data object TopSongs : Route
    data object Friends : Route

    /**
     * Requests this user sent and nobody answered, pushed over [Friends].
     *
     * A route and not a sheet because it is a page with its own header and its own refresh,
     * and because it is where a mistake gets undone — that deserves somewhere to stand rather
     * than an overlay that a stray tap dismisses.
     */
    data object SentRequests : Route
    data object Settings : Route

    /** Pushed over [Settings]. A route rather than a sheet because it is a full page with its
     *  own header, and because it is where a live theme change is judged — a sheet would
     *  cover the page whose colours are being changed. */
    data object AdvancedAppearance : Route

    /** Reached from the Lyrics tab. Owns the transport while open, so it is a route rather
     *  than a sheet over the player — see LyricsEditorScreen. */
    data object LyricsEditor : Route

    /**
     * Search for music on the internet, pushed over [Songs].
     *
     * A route and not an expansion of the Songs search field because the two answer different
     * questions — one asks what is already on the device, the other asks what exists at all —
     * and sharing a field would make every keystroke do both. A pushed page rather than a tab
     * because it is reached *from* Songs and has nowhere on the bottom bar to live: online
     * results are a detour from the library, not a fourth place to be.
     */
    data object OnlineSearch : Route
}

/** The three tabs inside [Route.NowPlaying]. */
enum class NowPlayingTab { LIBRARY, SONG, LYRICS }
