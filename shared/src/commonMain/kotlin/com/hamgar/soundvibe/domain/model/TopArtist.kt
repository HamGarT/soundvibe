package com.hamgar.soundvibe.domain.model

/**
 * One artist on the Home "Top artists" shelf, rolled up from the plays of the tracks credited
 * to them.
 *
 * The library has no artist entity — a [Song] only carries a name — so an artist here is
 * derived: their rank is the sum of their tracks' play counts. Their portrait is the cover of
 * whichever of their tracks has been played the most — but only for a listener's own files;
 * when the most-played track is an internet one (see [isOnline]) the caller swaps in the
 * artist's real photo, which is looked up from the same search a tap uses. [songs] is kept so
 * tapping the artist can start a queue rather than only playing the one face shown.
 */
data class TopArtist(
    val name: String,
    val artwork: SongArtwork,
    val playCount: Int,
    val songs: List<Song>,
) {
    /**
     * Whether the face on the shelf is an internet track's still rather than a file's cover.
     *
     * [songs] is ordered most-played first, so the first entry is the track whose [artwork]
     * shows — the one to ask about. A local face (this false) keeps the cover; an online one
     * wants the artist's own photo instead.
     */
    val isOnline: Boolean get() = songs.firstOrNull()?.isOnline == true
}
