package com.hamgar.soundvibe.domain.model

/**
 * What a search row points at — the chip that shows it and the tap that opens it.
 *
 * The type label YouTube Music prints in a row's second line ("Song · Daft Punk") is parsed
 * into one of these at the data edge, so nothing downstream ever matches on label text:
 * chips filter on this enum, and the tap reads it to decide between queueing a track and
 * going to fetch a collection.
 */
enum class OnlineSearchRowType {
    SONG,
    VIDEO,
    EPISODE,
    ALBUM,
    SINGLE,
    PLAYLIST,
    ARTIST,
}

/**
 * One row of internet search results, in the three shapes a row can actually be.
 *
 * Search answers with more than playable tracks: albums and playlists that become playable
 * only after another request, and artists that are pages rather than anything a player can
 * open. Faking the latter two as [Song]s would mean inventing ids, durations and formats the
 * response never carried — the very thing [OnlineResultRow] refuses to show — so the screen
 * works over this union and only the [Track] variant carries a [Song].
 *
 * [thumbUrl] is the response's own thumbnail rather than a constructed one: it arrives
 * already cropped for the row (square cover art, a 16:9 video still with no letterbox bars,
 * an artist avatar pre-cut to a circle), which is what a list box wants to show and what
 * [albumArtUri] (`hqdefault`, letterboxed) is not.
 */
sealed interface OnlineSearchRow {

    /** Unique within one response, stable across renders — LazyColumn's key. */
    val id: String

    val title: String

    /** Second line: the type label first, then the people — "Song · Daft Punk". */
    val subtitle: String

    /** The row's own thumbnail URL, or null when the response carried none. */
    val thumbUrl: String?

    /** True when the image arrives pre-cropped to a circle — artist avatars — so the row
     *  rounds its artwork to a full circle instead of the usual corner. */
    val isCircleThumb: Boolean
        get() = false

    val type: OnlineSearchRowType

    /** A row the player can open as it stands: a song, a video or an episode. */
    data class Track(
        val song: Song,
        /** [OnlineSearchRowType.SONG], [OnlineSearchRowType.VIDEO] or [OnlineSearchRowType.EPISODE]. */
        override val type: OnlineSearchRowType,
        override val subtitle: String,
        override val thumbUrl: String?,
    ) : OnlineSearchRow {
        override val id: String get() = song.id
        override val title: String get() = song.title
    }

    /** An album, single or playlist — playable, but only after its tracks are fetched.
     *  [playlistId] is YouTube's own collection id (`OLAK5uy…`, `PL…`). */
    data class Collection(
        val playlistId: String,
        /** [OnlineSearchRowType.ALBUM], [OnlineSearchRowType.SINGLE] or [OnlineSearchRowType.PLAYLIST]. */
        override val type: OnlineSearchRowType,
        override val title: String,
        override val subtitle: String,
        override val thumbUrl: String?,
    ) : OnlineSearchRow {
        override val id: String get() = "collection:$playlistId"
    }

    /** An artist row: a channel page, shown with its circular avatar. Playing one asks the
     *  channel for the songs it leads with — see `resolveArtist`. */
    data class Artist(
        /** The artist's channel id (`UC…`). */
        val browseId: String,
        override val title: String,
        override val subtitle: String,
        override val thumbUrl: String?,
    ) : OnlineSearchRow {
        override val id: String get() = "artist:$browseId"
        override val isCircleThumb: Boolean get() = true
        override val type: OnlineSearchRowType get() = OnlineSearchRowType.ARTIST
    }
}
