package com.hamgar.soundvibe.feature.topsongs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hamgar.soundvibe.domain.model.ListeningStatsSummary
import com.hamgar.soundvibe.domain.model.OnlineSearchRow
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.model.StatsPeriod
import com.hamgar.soundvibe.domain.model.TopArtist
import com.hamgar.soundvibe.domain.usecase.playback.PlayQueueUseCase
import com.hamgar.soundvibe.domain.usecase.onlinemusic.SearchOnlineUseCase
import com.hamgar.soundvibe.domain.usecase.stats.ObserveListeningStatsUseCase
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ListeningRecapViewModel(
    observeListeningStats: ObserveListeningStatsUseCase,
    private val playQueue: PlayQueueUseCase,
    private val searchOnline: SearchOnlineUseCase,
) : ViewModel() {
    val summary: StateFlow<ListeningStatsSummary> = observeListeningStats(StatsPeriod.MONTHLY)
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            ListeningStatsSummary(StatsPeriod.MONTHLY, 0, 0L, emptyList()),
        )

    private val _artistPhotos = MutableStateFlow<Map<String, String>>(emptyMap())
    val artistPhotos: StateFlow<Map<String, String>> = _artistPhotos
    private val lookedUpArtists = mutableSetOf<String>()

    init {
        viewModelScope.launch {
            summary.collect { stats ->
                stats.ranked.groupBy { it.song.artist }
                    .entries.sortedByDescending { entry -> entry.value.sumOf { it.playCount } }
                    .take(3)
                    .forEach { (name, _) ->
                        if (lookedUpArtists.add(name)) {
                            launch {
                                val photo = runCatching {
                                    searchOnline(name).filterIsInstance<OnlineSearchRow.Artist>()
                                        .firstOrNull { it.title.equals(name, ignoreCase = true) }
                                        ?.thumbUrl
                                }.getOrNull()
                                if (photo != null) _artistPhotos.value = _artistPhotos.value + (name to photo)
                            }
                        }
                    }
            }
        }
    }

    fun onSongClick(song: Song) {
        val songs = summary.value.ranked.map { it.song }
        val index = songs.indexOfFirst { it.id == song.id }
        if (index >= 0) playQueue(songs, index)
    }

    fun onArtistClick(artist: TopArtist) {
        if (artist.songs.isNotEmpty()) playQueue(artist.songs, 0)
    }
}
