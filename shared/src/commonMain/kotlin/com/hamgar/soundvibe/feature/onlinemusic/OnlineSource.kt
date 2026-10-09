package com.hamgar.soundvibe.feature.onlinemusic

/**
 * What an online tracks page is looking at.
 *
 * The album page and the artist page differ only in which repository call fills them: one asks
 * a collection for its tracks, the other asks a channel for the songs it leads with. Everything
 * after that — the header, the loading state, the action row, the list — is identical, so the
 * two share one view model and this is the one argument that tells it which fetch to make.
 */
sealed interface OnlineSource {
    data class Album(
        val playlistId: String,
        /**
         * Whether the page should swap its cover for a random track's once the list loads.
         *
         * The one album with no art of its own is the artist's "Show all" playlist: it is the
         * channel's song list, not a release with a cover, and its page opens with the artist's
         * avatar as a stand-in. When this is set, the header shows one of the loaded tracks'
         * covers instead — still the artist, from the art his own list carries.
         */
        val randomTrackCover: Boolean = false,
    ) : OnlineSource

    data class Artist(val browseId: String) : OnlineSource
}

/**
 * What an artist shelf's "See all" page is fetching: the section the shelf's header named.
 *
 * Not part of [OnlineSource] because the page is not a track list — it shows a grid of releases,
 * so it has its own view model and its own screen, and this is the one argument that tells that
 * view model which section to browse.
 */
data class OnlineArtistShelfSource(
    val browseId: String,
    val params: String?,
)
