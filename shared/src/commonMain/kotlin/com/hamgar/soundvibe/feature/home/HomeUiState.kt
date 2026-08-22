package com.hamgar.soundvibe.feature.home

import com.hamgar.soundvibe.domain.model.Friend
import com.hamgar.soundvibe.domain.model.PlaybackState
import com.hamgar.soundvibe.domain.model.Playlist
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.model.SongArtwork
import com.hamgar.soundvibe.domain.model.SongPlayStats

/**
 * How many crates Home's grid holds: two clean rows of two.
 *
 * One more than the three seeded on first run, so the last cell starts out empty and the grid
 * always reads as having room in it. Home is a summary — "All playlists" in the section header
 * goes to the full list.
 */
private const val CrateSlots = 4

data class HomeUiState(
    val nowSpinning: PlaybackState = PlaybackState.Idle,
    val topSongs: List<SongPlayStats> = emptyList(),
    val listeningNow: List<Friend> = emptyList(),
    /** Every crate, in storage order. [visibleCrates] is what the grid shows. */
    val crates: List<Playlist> = emptyList(),
    /**
     * The art of the first track in each crate, by crate id.
     *
     * Kept beside the crates rather than on them: a [Playlist] stores song ids, and what those
     * point at is the library's business. Joining the two is the ViewModel's job, and a crate
     * whose first track has since been deleted falls through to the next one that is still
     * there — see `HomeViewModel`.
     */
    val crateCovers: Map<String, SongArtwork> = emptyMap(),
    val recentlyPlayed: List<Song> = emptyList(),
) {
    /**
     * The crates Home actually shows: the user's own first, then as many seeded ones as there
     * is room left for.
     *
     * **A seeded crate with tracks in it counts as the user's.** Otherwise putting a song into
     * "Late Shift" and then making a second crate would push "Late Shift" — now holding real
     * content — off the screen, which reads as having lost it. What makes a seed displaceable
     * is being empty, not being seeded.
     *
     * Hard-capped at [CrateSlots]. Home's grid is a fixed shape, so the overflow goes to the
     * full playlists list rather than growing the section down the page.
     */
    val visibleCrates: List<Playlist>
        get() {
            val (spare, kept) = crates.partition { it.isSeeded && it.songIds.isEmpty() }
            return (kept + spare).take(CrateSlots)
        }
}
