package com.hamgar.soundvibe.domain.model

const val LIKED_SONGS_ID = "system-liked-songs"

data class Playlist(
    val id: String,
    val name: String,
    val songIds: List<String> = emptyList(),
    val coverUri: String? = null,
    /**
     * True for the three crates the app seeds on first run, false for anything the user made.
     *
     * A seeded crate stays seeded through a rename so the app can distinguish starter
     * playlists from ones the listener created.
     */
    val isSeeded: Boolean = false,
) {
    val trackCount: Int get() = songIds.size
    val isLikedSongs: Boolean get() = id == LIKED_SONGS_ID
}
