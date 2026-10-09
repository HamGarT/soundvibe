package com.hamgar.soundvibe.domain.model

/**
 * What an artist page answers with: the songs it leads with, and the shelves around them.
 *
 * The leading songs are what a tap on the artist is asking for — the same shelf YouTube Music
 * draws first. Behind that shelf sits its "Show all" button, which points at the channel's own
 * auto-playlist (`OLAK5uy_…`): the whole song list where the leading few were the preview. The
 * artist screen shows the shelf, and the button that opens the list carries [allSongsPlaylistId].
 *
 * The shelves around the songs are the rest of the page: releases ([albums], [singles]), the
 * artist's [videos], and the [relatedArtists] YouTube suggests. Any of them can be empty — an
 * artist the service has nothing for simply does not draw the section on the screen. Only the
 * sections YouTube Music actually publishes are modelled here; there is no "Appears On" or
 * "Compilations" because the artist response does not carry them.
 */
data class ArtistSongs(
    val topSongs: List<Song>,
    /** The auto-playlist "Show all" points at, whose tracks are the artist's full list. */
    val allSongsPlaylistId: String? = null,
    val albums: List<OnlineSearchRow.Collection> = emptyList(),
    val singles: List<OnlineSearchRow.Collection> = emptyList(),
    val videos: List<OnlineSearchRow.Track> = emptyList(),
    val relatedArtists: List<OnlineSearchRow.Artist> = emptyList(),
    /** The door under the albums shelf, when it advertises a fuller list. */
    val albumSeeAll: ArtistShelfDoor? = null,
    /** The door under the singles shelf, when it advertises a fuller list. */
    val singleSeeAll: ArtistShelfDoor? = null,
)

/**
 * A shelf's own "See all": the artist id and opaque `params` that fetch the fuller list, and
 * the shelf's title for the page that opens.
 */
data class ArtistShelfDoor(
    val browseId: String,
    val params: String?,
    val title: String,
)
