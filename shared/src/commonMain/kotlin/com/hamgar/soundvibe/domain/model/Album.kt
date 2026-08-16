package com.hamgar.soundvibe.domain.model

/** Derived from [Song]s that share the same album/artist — never persisted on its own. */
data class Album(
    val title: String,
    val artist: String,
    /** Taken from a track on it, so an album resolves its cover the way its songs do. */
    val cover: SongArtwork?,
    val songs: List<Song>,
) {
    val id: String get() = "$artist::$title"
}
