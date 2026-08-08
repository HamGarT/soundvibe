package com.hamgar.soundvibe.domain.model

/** Derived from [Song]s that share the same album/artist — never persisted on its own. */
data class Album(
    val title: String,
    val artist: String,
    val coverUri: String?,
    val songs: List<Song>,
) {
    val id: String get() = "$artist::$title"
}
