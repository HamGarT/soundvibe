package com.hamgar.soundvibe.domain.model

/**
 * The cover each crate wears when it has none of its own, by crate id.
 *
 * A crate stores song ids and nothing else, so what those point at is the library's business —
 * which is why this is a join rather than a field on [Playlist], and why the answer is only as
 * good as the last scan.
 *
 * **The last track added, and the last one still in the library.** A crate is worked on from
 * the bottom — songs go in at the end — so the newest addition is what the crate is about
 * right now, and the tile keeps up with it. Walking backwards also means a track deleted since
 * hands the job to the one before it rather than leaving a hole, and a crate whose tracks have
 * all gone is left out entirely so its tile falls back to the flat colour.
 *
 * Kept in one place because it is a rule, not a lookup: Home and the Crates shelf both ask the
 * question, and they must not answer it differently.
 */
fun crateCovers(crates: List<Playlist>, songs: List<Song>): Map<String, SongArtwork> {
    val library = songs.associateBy(Song::id)
    return crates.mapNotNull { crate ->
        crate.songIds.asReversed().firstNotNullOfOrNull { library[it]?.artwork }
            ?.let { crate.id to it }
    }.toMap()
}

/**
 * Up to three covers for a crate, one per track, newest first — the artwork for each card
 * in a stacked playlist tile. Tracks the library no longer has are skipped.
 */
fun crateStackCovers(crates: List<Playlist>, songs: List<Song>): Map<String, List<SongArtwork>> {
    val library = songs.associateBy(Song::id)
    return crates.associate { crate ->
        crate.id to crate.songIds.asReversed()
            .mapNotNull { library[it]?.artwork }
            .take(3)
    }
}
