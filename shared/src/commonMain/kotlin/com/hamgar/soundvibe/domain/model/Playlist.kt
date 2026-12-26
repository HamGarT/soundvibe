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
     * Home shows a fixed number of crates and lets the user's own displace the seeded ones, so
     * it has to be able to tell them apart for the life of the install — see `visibleCrates`.
     * A seeded crate stays seeded through a rename; what stops it being displaced is having
     * tracks in it, not what it is called.
     */
    val isSeeded: Boolean = false,
) {
    val trackCount: Int get() = songIds.size
    val isLikedSongs: Boolean get() = id == LIKED_SONGS_ID
}
