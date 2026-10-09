package com.hamgar.soundvibe.feature.onlinemusic

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hamgar.soundvibe.domain.model.ArtistShelfDoor
import com.hamgar.soundvibe.domain.model.OnlineSearchRow
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.usecase.onlinemusic.LoadOnlineArtistTracksUseCase
import com.hamgar.soundvibe.domain.usecase.onlinemusic.LoadOnlineCollectionUseCase
import com.hamgar.soundvibe.domain.usecase.playback.ObservePlaybackStateUseCase
import com.hamgar.soundvibe.domain.usecase.playback.PlayQueueUseCase
import kotlin.collections.randomOrNull
import kotlin.random.Random
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** What an online tracks page is showing. */
data class OnlineTracksUiState(
    val tracks: List<Song> = emptyList(),
    /** Non-null only on an artist page, when the shelf's "Show all" names the full song list. */
    val allSongsPlaylistId: String? = null,
    /** The cover the page prefers once its content has arrived: a random track's cover on the
     *  artist's "Show all" page, which has no art of its own. Null — keep the opener's
     *  thumbnail — on an artist page and a plain album, and before a page has loaded. */
    val headerThumbUrl: String? = null,
    val isLoading: Boolean = false,
    val hasError: Boolean = false,
    val currentSongId: String? = null,
    /** The shelves an artist page draws below the songs, empty everywhere else. */
    val albums: List<OnlineSearchRow.Collection> = emptyList(),
    val singles: List<OnlineSearchRow.Collection> = emptyList(),
    val videos: List<OnlineSearchRow.Track> = emptyList(),
    val relatedArtists: List<OnlineSearchRow.Artist> = emptyList(),
    val albumSeeAll: ArtistShelfDoor? = null,
    val singleSeeAll: ArtistShelfDoor? = null,
)

/**
 * One internet page's tracks — an album, single, playlist or artist.
 *
 * The header (name, byline, cover) comes from the search row that opened the page and is drawn
 * from navigation, not from here; this view model owns only the tracks and the three states
 * they can be in. That is deliberate: the row already carried everything the header needs, so
 * the page can look complete the instant it slides in rather than blanking while a request for
 * facts it already had comes back. An artist page additionally carries the "Show all" id its
 * shelf offers, so the page can point at the full song list without fetching it up front.
 */
class OnlineTracksViewModel(
    private val source: OnlineSource,
    private val loadCollection: LoadOnlineCollectionUseCase,
    private val loadArtist: LoadOnlineArtistTracksUseCase,
    private val playQueue: PlayQueueUseCase,
    observePlaybackState: ObservePlaybackStateUseCase,
) : ViewModel() {

    private data class Result(
        val tracks: List<Song> = emptyList(),
        val allSongsPlaylistId: String? = null,
        /** The cover the page prefers once loaded — see [OnlineTracksUiState.headerThumbUrl]. */
        val headerThumbUrl: String? = null,
        val isLoading: Boolean = false,
        val hasError: Boolean = false,
        val albums: List<OnlineSearchRow.Collection> = emptyList(),
        val singles: List<OnlineSearchRow.Collection> = emptyList(),
        val videos: List<OnlineSearchRow.Track> = emptyList(),
        val relatedArtists: List<OnlineSearchRow.Artist> = emptyList(),
        val albumSeeAll: ArtistShelfDoor? = null,
        val singleSeeAll: ArtistShelfDoor? = null,
    )

    private val result = MutableStateFlow(Result(isLoading = true))

    val uiState: StateFlow<OnlineTracksUiState> =
        combine(result, observePlaybackState()) { state, playback ->
            OnlineTracksUiState(
                tracks = state.tracks,
                allSongsPlaylistId = state.allSongsPlaylistId,
                headerThumbUrl = state.headerThumbUrl,
                isLoading = state.isLoading,
                hasError = state.hasError,
                currentSongId = playback.currentSong?.id,
                albums = state.albums,
                singles = state.singles,
                videos = state.videos,
                relatedArtists = state.relatedArtists,
                albumSeeAll = state.albumSeeAll,
                singleSeeAll = state.singleSeeAll,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), OnlineTracksUiState(isLoading = true))

    init {
        load()
    }

    /** Fetches the page's tracks, reporting the three states rather than throwing at the UI. */
    private fun load() {
        result.value = Result(isLoading = true)
        viewModelScope.launch {
            result.value = try {
                when (source) {
                    is OnlineSource.Album -> {
                        val tracks = loadCollection(source.playlistId)
                        Result(
                            tracks = tracks,
                            headerThumbUrl = if (source.randomTrackCover) {
                                tracks.randomTrackCover()
                            } else {
                                null
                            },
                        )
                    }
                    is OnlineSource.Artist -> {
                        val songs = loadArtist(source.browseId)
                        Result(
                            tracks = songs.topSongs,
                            allSongsPlaylistId = songs.allSongsPlaylistId,
                            albums = songs.albums,
                            singles = songs.singles,
                            videos = songs.videos,
                            relatedArtists = songs.relatedArtists,
                            albumSeeAll = songs.albumSeeAll,
                            singleSeeAll = songs.singleSeeAll,
                        )
                    }
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                // The network failing and the upstream refusing look the same from here; the
                // screen says one honest thing about both and offers the retry.
                Result(hasError = true)
            }
        }
    }

    fun onRetry() = load()

    /** Plays from the top, in order — shuffle off, since "Play all" is the in-order option. */
    fun onPlayAll() {
        val tracks = result.value.tracks
        if (tracks.isEmpty()) return
        playQueue(tracks, startIndex = 0)
    }

    /** Shuffles: the queue keeps the page's order and the start is picked at random within it. */
    fun onShuffle() {
        val tracks = result.value.tracks
        if (tracks.isEmpty()) return
        playQueue(tracks, startIndex = Random.nextInt(tracks.size))
    }

    fun onTrackClick(index: Int) {
        val tracks = result.value.tracks
        if (index !in tracks.indices) return
        playQueue(tracks, startIndex = index)
    }

    /** A video shelf card plays on its own — it is not part of the page's queue. */
    fun onVideoClick(video: OnlineSearchRow.Track) {
        playQueue(listOf(video.song), startIndex = 0)
    }

    /** One of the loaded tracks' covers, picked at random, or null when none carried artwork. */
    private fun List<Song>.randomTrackCover(): String? =
        filter { it.albumArtUri != null }.randomOrNull()?.albumArtUri
}
