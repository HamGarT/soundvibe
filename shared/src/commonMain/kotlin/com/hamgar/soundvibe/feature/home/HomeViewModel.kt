package com.hamgar.soundvibe.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.model.StatsPeriod
import com.hamgar.soundvibe.domain.usecase.stats.ObserveRecentlyPlayedUseCase
import com.hamgar.soundvibe.domain.usecase.playback.ObservePlaybackStateUseCase
import com.hamgar.soundvibe.domain.usecase.playback.PlayQueueUseCase
import com.hamgar.soundvibe.domain.usecase.playlist.ObservePlaylistsUseCase
import com.hamgar.soundvibe.domain.usecase.social.ObserveFriendsUseCase
import com.hamgar.soundvibe.domain.usecase.stats.ObserveListeningStatsUseCase
import com.hamgar.soundvibe.domain.usecase.stats.RecordPlayUseCase
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/** Composes the five Home shortcuts from data other screens already own — Home has no
 *  state of its own beyond what it borrows.
 *
 *  [HomeUiState.recentlyPlayed] is a placeholder (first N of the library, not actually
 *  ordered by recency) until [com.hamgar.soundvibe.domain.repository.ListeningStatsRepository]
 *  exposes ordered play history rather than just per-period aggregates. */

//A ViewModel is an object whose job is to hold and manage the UI's data.
/** Rows the design's "Recently played" section shows. */
private const val RecentlyPlayedLimit = 4

class HomeViewModel(
    observePlaybackState: ObservePlaybackStateUseCase,
    observeListeningStats: ObserveListeningStatsUseCase,
    observeFriends: ObserveFriendsUseCase,
    observePlaylists: ObservePlaylistsUseCase,
    observeRecentlyPlayed: ObserveRecentlyPlayedUseCase,
    private val playQueue: PlayQueueUseCase,
) : ViewModel() {


    //uiState: This is the current state of the screen
    //Simple example
    //  var count by mutableStateOf(0)
    //        private set
    //    fun increment() {
    //        count++
    //    }

    //Remember when we talked about the ViewModel being the brain?
    //The UI needs a way to know when the brain changes.
    //That's what StateFlow is.
    //Instead of forcing your app to manually check for updates every time a user gets a new friend online,
    // plays a song, or changes their playlist, this setup connects 5 real-time data pipes directly into the blender.
    // Whenever anything inside one of those pipes changes, the blender automatically mixes a fresh batch of display data
    // (HomeUiState) and sends it straight to the screen.
    //The combine function sits there watching all 5 streams at once. As soon as any single one updates, it grabs the newest values from all 5 and packages them cleanly into your HomeUiState.
    val uiState: StateFlow<HomeUiState> = combine(  //a StateFlow is observable. It says:  "Here's my current value, and I'll notify you whenever it changes. Whenever the ViewModel updates the state, everyone listening immediately receives the new value."
        //These 5 streams bring in live data from different parts of your app:
        observePlaybackState(),
        observeListeningStats(StatsPeriod.DAILY), // combine() says: "Whenever any of these streams changes, build a new HomeUiState."
        observeFriends(),
        observePlaylists(),
        observeRecentlyPlayed(RecentlyPlayedLimit),
    ) { playback, stats, friends, playlists, recentlyPlayed -> //{ playback, stats, friends, playlists, recentlyPlayed -> is just receiving the latest value from each stream.
        HomeUiState(
            nowSpinning = playback,
            topSongs = stats.ranked.take(5),
            listeningNow = friends.filter { it.isOnline },
            crates = playlists,
            recentlyPlayed = recentlyPlayed,
        )
        //stateIn converts that raw combined stream into a StateFlow—a special container that always holds the absolute latest state so the screen can read it instantly on startup.
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    /**
     * Plays the recently-played row from the tapped track onward, so next and previous have
     * somewhere to go — a queue of one leaves both buttons dead.
     */
    fun onSongClick(song: Song) {
        val songs = uiState.value.recentlyPlayed
        val index = songs.indexOfFirst { it.id == song.id }
        if (index >= 0) playQueue(songs, index) else playQueue(listOf(song), 0)
    }
}
