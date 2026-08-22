package com.hamgar.soundvibe.domain.model

/**
 * The cover each crate wears when it has none of its own, by crate id.
 *
 * A crate stores song ids and nothing else, so what those point at is the library's business —
 * which is why this is a join rather than a field on [Playlist], and why the answer is only as
 * good as the last scan.
 *
 * **The first track still in the library, not the first id.** A crate whose opening track was
 * deleted since should show the next one rather than a hole, and a crate whose tracks have all
 * gone is left out entirely so the tile falls back to its flat colour.
 *
 * Kept in one place because it is a rule, not a lookup: Home and the Crates shelf both ask the
 * question, and they must not answer it differently.
 */
fun crateCovers(crates: List<Playlist>, songs: List<Song>): Map<String, SongArtwork> {
    val library = songs.associateBy(Song::id)
    return crates.mapNotNull { crate ->
        crate.songIds.firstNotNullOfOrNull { library[it]?.artwork }?.let { crate.id to it }
    }.toMap()
}
