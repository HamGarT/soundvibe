package com.hamgar.soundvibe.feature.home

import com.hamgar.soundvibe.domain.model.Friend
import com.hamgar.soundvibe.domain.model.OnlineSearchRow
import com.hamgar.soundvibe.domain.model.PlaybackState
import com.hamgar.soundvibe.domain.model.Playlist
import com.hamgar.soundvibe.domain.model.LIKED_SONGS_ID
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.model.SongArtwork
import com.hamgar.soundvibe.domain.model.TopArtist

/**
 * How many crates Home's carousel holds.
 *
 * Home is a summary; the section header opens the full playlist list.
 */
private const val CrateSlots = 4

data class HomeRecommendations(
    val isLoading: Boolean = true,
    val songs: List<OnlineSearchRow.Track> = emptyList(),
    val playlists: List<OnlineSearchRow.Collection> = emptyList(),
    val albums: List<OnlineSearchRow.Collection> = emptyList(),
) {
    val isEmpty: Boolean
        get() = songs.isEmpty() && playlists.isEmpty() && albums.isEmpty()
}

data class HomeUiState(
    val nowSpinning: PlaybackState = PlaybackState.Idle,
    val listeningNow: List<Friend> = emptyList(),
    /** Every crate, in storage order. [visibleCrates] shows the fullest first. */
    val crates: List<Playlist> = emptyList(),
    val crateArtwork: Map<String, List<SongArtwork>> = emptyMap(),
    val recentlyPlayed: List<Song> = emptyList(),
    /** The listener's own most-played artists, rolled up from the stats. */
    val topArtists: List<TopArtist> = emptyList(),
    /** YouTube Music's worldwide chart artists. Empty until the fetch lands, or if it fails. */
    val globalArtists: List<OnlineSearchRow.Artist> = emptyList(),
    val recommendations: HomeRecommendations = HomeRecommendations(),
) {
    /** Show the playlists with the most tracks first; equal counts keep storage order. */
    val visibleCrates: List<Playlist>
        get() = crates.filterNot { it.id == LIKED_SONGS_ID }
            .sortedByDescending { it.trackCount }
            .take(CrateSlots)
}
