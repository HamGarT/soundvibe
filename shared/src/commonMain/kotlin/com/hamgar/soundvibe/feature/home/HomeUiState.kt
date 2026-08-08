package com.hamgar.soundvibe.feature.home

import com.hamgar.soundvibe.domain.model.Friend
import com.hamgar.soundvibe.domain.model.PlaybackState
import com.hamgar.soundvibe.domain.model.Playlist
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.model.SongPlayStats

data class HomeUiState(
    val nowSpinning: PlaybackState = PlaybackState.Idle,
    val topSongs: List<SongPlayStats> = emptyList(),
    val listeningNow: List<Friend> = emptyList(),
    val crates: List<Playlist> = emptyList(),
    val recentlyPlayed: List<Song> = emptyList(),
)
