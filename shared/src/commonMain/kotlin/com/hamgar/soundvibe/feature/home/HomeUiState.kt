package com.hamgar.soundvibe.feature.home

import com.hamgar.soundvibe.domain.model.Album
import com.hamgar.soundvibe.domain.model.Friend
import com.hamgar.soundvibe.domain.model.OnlineSearchRow
import com.hamgar.soundvibe.domain.model.PlaybackState
import com.hamgar.soundvibe.domain.model.Playlist
import com.hamgar.soundvibe.domain.model.LIKED_SONGS_ID
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.model.SongArtwork
import com.hamgar.soundvibe.domain.model.SongPlayStats
import com.hamgar.soundvibe.domain.model.TopArtist

/**
 * How many crates Home's carousel holds.
 *
 * Home is a summary; the section header opens the full playlist list.
 */
private const val CrateSlots = 4

enum class OnlineSongsStatus { LOADING, CHARTS, SEARCH, UNAVAILABLE }

data class HomeUiState(
    val nowSpinning: PlaybackState = PlaybackState.Idle,
    val topSongs: List<SongPlayStats> = emptyList(),
    val listeningNow: List<Friend> = emptyList(),
    /** Every crate, in storage order. [visibleCrates] is what the carousel shows. */
    val crates: List<Playlist> = emptyList(),
    val crateArtwork: Map<String, List<SongArtwork>> = emptyMap(),
    val recentlyPlayed: List<Song> = emptyList(),
    val bubbleSongs: List<Song> = emptyList(),
    val albums: List<Album> = emptyList(),
    /** The listener's own most-played artists, rolled up from the stats. */
    val topArtists: List<TopArtist> = emptyList(),
    /** YouTube Music's worldwide chart artists. Empty until the fetch lands, or if it fails. */
    val globalArtists: List<OnlineSearchRow.Artist> = emptyList(),
    val globalSongs: List<Song> = emptyList(),
    val onlineSongsStatus: OnlineSongsStatus = OnlineSongsStatus.LOADING,
) {
    /** Prioritize the playing crate, then filled crates. */
    val visibleCrates: List<Playlist>
        get() {
            val (spare, kept) = crates.filterNot { it.id == LIKED_SONGS_ID }
                .partition { it.isSeeded && it.songIds.isEmpty() }
            val ordered = kept + spare
            // Looked for across the whole order rather than inside the four that fit, so a
            // crate being played is pulled up onto the row instead of being cut from it.
            val playing = nowSpinning.currentSong?.id
                ?.let { song -> ordered.firstOrNull { song in it.songIds } }
            return (listOfNotNull(playing) + ordered.filterNot { it.id == playing?.id })
                .take(CrateSlots)
        }
}
