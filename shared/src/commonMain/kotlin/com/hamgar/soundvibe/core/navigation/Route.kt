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

    /**
     * The device's own songs, reached from the Library shelf rather than a tab of its own —
     * a local library is something you browse, not a place you navigate to.
     */
    data object Downloads : Route
    data object Playlists : Route
    data object PlaylistShelf : Route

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
    data object TopSongsPoster : Route
    data object ListeningRecap : Route
    data object Friends : Route
    /** The full-screen room shown after joining a friend's live audio. */
    data object ListeningTogether : Route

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
     *  own header, and because it is where a live theme change is judged �?" a sheet would
     *  cover the page whose colours are being changed. */
    data object AdvancedAppearance : Route

    /** AI-generated message based on today's listening. */
    data object DailyInsight : Route

    /** Reached from the Lyrics tab. Owns the transport while open, so it is a route rather
     *  than a sheet over the player — see LyricsEditorScreen. */
    data object LyricsEditor : Route

    /**
     * Search for music on the internet, at the middle tab of the bottom bar.
     *
     * A route and not an expansion of the Songs search field because the two answer different
     * questions — one asks what is already on the device, the other asks what exists at all —
     * and sharing a field would make every keystroke do both. It used to be pushed over Songs;
     * the bar grew a Search tab so the whole internet stays a tap away from every shelf, and
     * its back arrow hands off to whatever screen sits beneath it.
     */
    data object OnlineSearch : Route

    /**
     * One discovery category ("Pop", "Workout") pushed over [OnlineSearch].
     *
     * Holds the catalog id, not the [com.hamgar.soundvibe.domain.model.DiscoveryCategory] — the
     * same rule as [PlaylistDetail], and it keeps the tile copy in one place. The page resolves
     * it to a search phrase and shows the internet results for it.
     */
    data class DiscoveryCategory(val categoryId: String) : Route

    /**
     * One internet album, single or playlist, pushed over [OnlineSearch].
     *
     * Carries the [title], [subtitle] and [thumbUrl] the search row already showed rather than
     * only the [playlistId]. The page is opened *from* that row, so it can draw its header the
     * instant it appears and then fill in tracks — instead of a blank page while a second
     * request for facts it was already given comes back. Those three are a snapshot by design:
     * a route describes where you are, and the header is the thing you tapped, not a live
     * reference to a collection the app has no way to re-read.
     */
    data class OnlineAlbum(
        val playlistId: String,
        val title: String,
        val subtitle: String,
        val thumbUrl: String?,
    ) : Route

    /**
     * One internet artist, pushed over [OnlineSearch].
     *
     * The same shape as [OnlineAlbum]: [browseId] is what fetches the leading songs, and the
     * name and avatar the row already showed are what the header draws before they arrive.
     */
    data class OnlineArtist(
        val browseId: String,
        val title: String,
        val subtitle: String,
        val thumbUrl: String?,
    ) : Route

    /**
     * The full song list behind an artist's popular ones, pushed over [OnlineArtist].
     *
     * Carries no channel id because the list is the auto-playlist ("Show all" on the top songs
     * shelf) the artist page resolved — a collection like any album, played through the same
     * round trip. [title] and [subtitle] are still the artist's own, so this page keeps the
     * artist page's name and byline; its cover is the artist's [thumbUrl] only until the list
     * loads, then one of the list's own track covers takes over — the playlist has no art of
     * its own, and the artist is already in his tracks.
     */
    data class OnlineArtistSongs(
        val playlistId: String,
        val title: String,
        val subtitle: String,
        val thumbUrl: String?,
    ) : Route

    /**
     * The full list behind an artist shelf's "See all", pushed over [OnlineArtist].
     *
     * Carries the [browseId] and opaque [params] the shelf's header named, plus the shelf's
     * [title] for the page. It is a section request rather than a channel request, which is the
     * whole point: the artist page previewed a handful of releases and this is the whole list.
     */
    data class OnlineArtistShelf(
        val browseId: String,
        val params: String?,
        val title: String,
    ) : Route
}

/** The three tabs inside [Route.NowPlaying]. */
enum class NowPlayingTab { LIBRARY, SONG, LYRICS }
