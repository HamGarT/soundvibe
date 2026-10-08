package com.hamgar.soundvibe.domain.model

/**
 * What an artist page answers with: the songs it leads with, and the fuller list behind them.
 *
 * The leading songs are what a tap on the artist is asking for — the same shelf YouTube Music
 * draws first. Behind that shelf sits its "Show all" button, which points at the channel's own
 * auto-playlist (`OLAK5uy_…`): the whole song list where the leading few were the preview. The
 * artist screen shows the shelf, and the button that opens the list carries [allSongsPlaylistId].
 */
data class ArtistSongs(
    val topSongs: List<Song>,
    /** The auto-playlist "Show all" points at, whose tracks are the artist's full list. */
    val allSongsPlaylistId: String? = null,
)