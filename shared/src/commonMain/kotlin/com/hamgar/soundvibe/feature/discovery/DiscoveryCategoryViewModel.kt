package com.hamgar.soundvibe.feature.discovery

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hamgar.soundvibe.domain.model.DiscoveryCatalog
import com.hamgar.soundvibe.domain.model.OnlineSearchRow
import com.hamgar.soundvibe.domain.model.OnlineSearchRowType
import com.hamgar.soundvibe.domain.usecase.onlinemusic.SearchOnlineUseCase
import com.hamgar.soundvibe.domain.usecase.playback.ObservePlaybackStateUseCase
import com.hamgar.soundvibe.domain.usecase.playback.PlayQueueUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * One discovery category's shelves, fetched with the same internet search the field performs.
 *
 * The category is resolved from its id through [DiscoveryCatalog] rather than carried in the
 * route, so the route stays a reference (the id) and the copy lives in one place. Its
 * [com.hamgar.soundvibe.domain.model.DiscoveryCategory.query] is what is searched; the raw
 * response is partitioned into the page's four shelves here, at the one seam that knows what a
 * shelf wants.
 */
class DiscoveryCategoryViewModel(
    categoryId: String,
    private val searchOnline: SearchOnlineUseCase,
    private val playQueue: PlayQueueUseCase,
    observePlaybackState: ObservePlaybackStateUseCase,
) : ViewModel() {

    private val category = DiscoveryCatalog.byId(categoryId)

    private data class Result(
        val songs: List<OnlineSearchRow.Track> = emptyList(),
        val albums: List<OnlineSearchRow.Collection> = emptyList(),
        val playlists: List<OnlineSearchRow.Collection> = emptyList(),
        val artists: List<OnlineSearchRow.Artist> = emptyList(),
        val isLoading: Boolean = false,
        val hasError: Boolean = false,
        val hasLoaded: Boolean = false,
    )

    private val result = MutableStateFlow(Result(isLoading = category != null))

    val uiState: StateFlow<DiscoveryCategoryUiState> =
        combine(result, observePlaybackState()) { state, playback ->
            DiscoveryCategoryUiState(
                category = category,
                songs = state.songs,
                albums = state.albums,
                playlists = state.playlists,
                artists = state.artists,
                isLoading = state.isLoading,
                hasError = state.hasError,
                hasLoaded = state.hasLoaded,
                currentSongId = playback.currentSong?.id,
            )
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            DiscoveryCategoryUiState(category = category, isLoading = category != null),
        )

    init {
        if (category != null) load() else result.value = Result(hasError = true, hasLoaded = true)
    }

    private fun load() {
        val active = category ?: return
        result.value = Result(isLoading = true)
        viewModelScope.launch {
            result.value = try {
                val rows = searchOnline(active.query)
                val collections = rows.filterIsInstance<OnlineSearchRow.Collection>()
                Result(
                    songs = rows.filterIsInstance<OnlineSearchRow.Track>(),
                    albums = collections.filter {
                        it.type == OnlineSearchRowType.ALBUM || it.type == OnlineSearchRowType.SINGLE
                    },
                    playlists = collections.filter { it.type == OnlineSearchRowType.PLAYLIST },
                    artists = rows.filterIsInstance<OnlineSearchRow.Artist>(),
                    hasLoaded = true,
                )
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                Result(hasError = true, hasLoaded = true)
            }
        }
    }

    fun onRetry() = load()

    /** Plays the songs shelf from [index], so next and previous have somewhere to go. */
    fun onSongClick(index: Int) {
        val songs = result.value.songs
        if (index !in songs.indices) return
        playQueue(songs.map { it.song }, startIndex = index)
    }
}
