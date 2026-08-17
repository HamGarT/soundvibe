package com.hamgar.soundvibe.domain.model

/** Derived from [Song]s the platform groups together — never persisted on its own. */
data class Album(
    /**
     * Stable within one scan and unique across the list. Not `"$artist::$title"`: the artist
     * shown is now derived from the tracks rather than read off one of them, so two different
     * albums could produce the same pair. See `ObserveAlbumsUseCase`.
     */
    val id: String,
    val title: String,
    /** Whoever the record is *by* — one name if the tracks agree, "Various artists" if not. */
    val artist: String,
    /** Taken from a track on it, so an album resolves its cover the way its songs do. */
    val cover: SongArtwork?,
    val songs: List<Song>,
)
