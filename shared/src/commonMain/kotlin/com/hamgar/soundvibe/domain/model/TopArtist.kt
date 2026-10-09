package com.hamgar.soundvibe.domain.model

/**
 * One artist on the Home "Top artists" shelf, rolled up from the plays of the tracks credited
 * to them.
 *
 * The library has no artist entity — a [Song] only carries a name — so an artist here is
 * derived: their rank is the sum of their tracks' play counts, and their portrait is the cover
 * of whichever of their tracks has been played the most. [songs] is kept so tapping the artist
 * can start a queue rather than only playing the one face shown.
 */
data class TopArtist(
    val name: String,
    val artwork: SongArtwork,
    val playCount: Int,
    val songs: List<Song>,
)
