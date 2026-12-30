package com.hamgar.soundvibe.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hamgar.soundvibe.domain.model.OnlineSearchRow
import com.hamgar.soundvibe.domain.model.OnlineSearchRowType
import com.hamgar.soundvibe.domain.model.Playlist
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.model.SongArtwork
import com.hamgar.soundvibe.domain.model.SongPlayStats
import com.hamgar.soundvibe.domain.model.StatsPeriod
import com.hamgar.soundvibe.domain.model.TopArtist
import com.hamgar.soundvibe.domain.model.artwork
import com.hamgar.soundvibe.domain.usecase.library.ObserveSongsUseCase
import com.hamgar.soundvibe.domain.usecase.onlinemusic.LoadGlobalArtistsUseCase
import com.hamgar.soundvibe.domain.usecase.onlinemusic.LoadGlobalSongsUseCase
import com.hamgar.soundvibe.domain.usecase.onlinemusic.LoadOnlineRecommendationsUseCase
import com.hamgar.soundvibe.domain.usecase.onlinemusic.ObserveOnlineTracksUseCase
import com.hamgar.soundvibe.domain.usecase.onlinemusic.SearchOnlineUseCase
import com.hamgar.soundvibe.domain.usecase.stats.ObserveRecentlyPlayedUseCase
import com.hamgar.soundvibe.domain.usecase.playback.AddToQueueUseCase
import com.hamgar.soundvibe.domain.usecase.playback.ObservePlaybackStateUseCase
import com.hamgar.soundvibe.domain.usecase.playback.PlayNextUseCase
import com.hamgar.soundvibe.domain.usecase.playback.PlayQueueUseCase
import com.hamgar.soundvibe.domain.usecase.playlist.ObservePlaylistsUseCase
import com.hamgar.soundvibe.domain.usecase.social.ObserveFriendsUseCase
import com.hamgar.soundvibe.domain.usecase.stats.ObserveListeningStatsUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Composes the five Home shortcuts from data other screens already own — Home has no
 *  state of its own beyond what it borrows.
 *
 *  [HomeUiState.recentlyPlayed] is a placeholder (first N of the library, not actually
 *  ordered by recency) until [com.hamgar.soundvibe.domain.repository.ListeningStatsRepository]
 *  exposes ordered play history rather than just per-period aggregates. */

/** Tracks the "Recently played" carousel shows, three to a page. */
private const val RecentlyPlayedLimit = 12
private const val BubbleSongLimit = 10
private const val BubblePicksPerSource = 2

/** Portraits the "Top artists" shelf holds. */
private const val TopArtistsLimit = 10

private data class HomeCrates(
    val playlists: List<Playlist>,
    val artwork: Map<String, List<SongArtwork>>,
    val librarySongs: List<Song>,
    val likedSongs: List<Song>,
    val playlistSongs: List<Song>,
)

private data class HomeStats(
    val ranked: List<SongPlayStats>,
    val artists: List<OnlineSearchRow.Artist>,
    val photos: Map<String, String>,
    val recommendations: HomeRecommendations,
)

class HomeViewModel(
    observePlaybackState: ObservePlaybackStateUseCase,
    private val observeListeningStats: ObserveListeningStatsUseCase,
    observeFriends: ObserveFriendsUseCase,
    observePlaylists: ObservePlaylistsUseCase,
    observeSongs: ObserveSongsUseCase,
    observeOnlineTracks: ObserveOnlineTracksUseCase,
    private val observeRecentlyPlayed: ObserveRecentlyPlayedUseCase,
    loadGlobalArtists: LoadGlobalArtistsUseCase,
    private val loadGlobalSongs: LoadGlobalSongsUseCase,
    private val searchOnline: SearchOnlineUseCase,
    private val playQueue: PlayQueueUseCase,
    private val loadOnlineRecommendations: LoadOnlineRecommendationsUseCase,
    private val playNext: PlayNextUseCase,
    private val addToQueue: AddToQueueUseCase,
) : ViewModel() {

    /**
     * YouTube Music's worldwide chart artists, fetched once when Home is built.
     *
     * A one-shot load rather than an observed flow: the charts are not the app's data, so
     * there is nothing to keep a subscription open for. A failed fetch leaves the shelf empty
     * and silent — it is a bonus beside the listener's own artists, not a reason to show an
     * error over the whole page.
     */
    private val globalArtists = MutableStateFlow<List<OnlineSearchRow.Artist>>(emptyList())
    private val recommendations = MutableStateFlow(HomeRecommendations())
    private var recommendationsJob: Job? = null
    private val _bubbleSongs = MutableStateFlow<List<Song>>(emptyList())
    val bubbleSongs: StateFlow<List<Song>> = _bubbleSongs.asStateFlow()
    private var bubbleLoadJob: Job? = null

    /**
     * Real portraits for the listener's own shelf, keyed by artist name.
     *
     * The library holds no artist photo — an artist is only a name on a [Song] — so a top artist
     * that came from an internet track would otherwise wear that track's video still. Those are
     * looked up the same way a tap resolves the channel, one search each, and cached here. Empty
     * until resolved, and left empty when the search names no artist, where the track's own cover
     * keeps standing in.
     */
    private val artistPhotos = MutableStateFlow<Map<String, String>>(emptyMap())

    /** Names already looked up, so a re-emission of the stats does not search for them again. */
    private val artistPhotoLookups = mutableSetOf<String>()

    init {
        viewModelScope.launch {
            runCatching { loadGlobalArtists() }
                .onSuccess { globalArtists.value = it }
        }
        refreshRecommendations()
        resolveOnlineArtistPhotos()
    }

    fun refreshRecommendations() {
        if (recommendationsJob?.isActive == true) return
        recommendationsJob = viewModelScope.launch {
            recommendations.value = HomeRecommendations()
            val rows = loadOnlineRecommendations()
            val tracks = rows.filterIsInstance<OnlineSearchRow.Track>().take(4).map { row ->
                row.copy(song = row.song.copy(albumArtUri = row.thumbUrl ?: row.song.albumArtUri))
            }
            val collections = rows.filterIsInstance<OnlineSearchRow.Collection>()
            recommendations.value = HomeRecommendations(
                isLoading = false,
                songs = tracks,
                playlists = collections.filter { it.type == OnlineSearchRowType.PLAYLIST }.take(4),
                albums = collections.filter { it.type == OnlineSearchRowType.ALBUM }.take(4),
            )
        }
    }

    /**
     * Fills [artistPhotos] for the online artists on the shelf.
     *
     * Watches the same stats the shelf is built from, so it covers exactly the artists that will
     * be shown, and resolves each name once — already-tried names are not searched again on the
     * next play. A name that finds no artist is dropped from the tried set so a later play retries,
     * rather than letting a transient failure pin a still in place for the session.
     */
    private fun resolveOnlineArtistPhotos() {
        viewModelScope.launch {
            observeListeningStats(StatsPeriod.DAILY).collect { stats ->
                topArtists(stats.ranked, photos = emptyMap()).forEach { artist ->
                    if (artist.isOnline && artistPhotoLookups.add(artist.name)) {
                        launch {
                            val url = runCatching {
                                searchOnline(artist.name)
                                    .filterIsInstance<OnlineSearchRow.Artist>()
                                    .firstOrNull()
                                    ?.thumbUrl
                            }.getOrNull()
                            if (url != null) {
                                artistPhotos.value = artistPhotos.value + (artist.name to url)
                            } else {
                                artistPhotoLookups.remove(artist.name)
                            }
                        }
                    }
                }
            }
        }
    }

    /**
     * A "Top artists" tap that has been resolved to a real channel, for the screen to open.
     *
     * The listener's own shelf carries only a name, so the channel is looked up first; the
     * event hands the screen the same [OnlineSearchRow.Artist] a search result would, so both
     * shelves land on the one internet artist page.
     */
    private val _openArtist = MutableSharedFlow<OnlineSearchRow.Artist>(extraBufferCapacity = 1)
    val openArtist: SharedFlow<OnlineSearchRow.Artist> = _openArtist.asSharedFlow()


    //uiState: This is the current state of the screen
    //Simple example
    //  var count by mutableStateOf(0)
    //        private set
    //    fun increment() {
    //        count++
    //    }

    private val librarySongs = observeSongs()
    private val cratesWithArtwork = combine(
        observePlaylists(),
        librarySongs,
        observeOnlineTracks(),
    ) { crates, songs, onlineTracks ->
        val byId = (songs + onlineTracks).associateBy(Song::id)
        val tracksByCrate = crates.associate { crate ->
            crate.id to crate.songIds.mapNotNull { byId[it] }
        }
        HomeCrates(
            playlists = crates,
            artwork = crates.associate { crate ->
                crate.id to (listOfNotNull(crate.coverUri?.let { SongArtwork(songUri = it) }) +
                    tracksByCrate.getValue(crate.id).map { it.artwork })
                    .distinctBy(SongArtwork::songUri)
                    .take(3)
            },
            librarySongs = songs,
            likedSongs = crates.firstOrNull(Playlist::isLikedSongs)
                ?.let { tracksByCrate.getValue(it.id) }.orEmpty(),
            playlistSongs = crates.filterNot(Playlist::isLikedSongs)
                .flatMap { tracksByCrate.getValue(it.id) },
        )
    }.flowOn(Dispatchers.Default)
        .shareIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), replay = 1)

    private val statsWithCharts = combine(
        observeListeningStats(StatsPeriod.DAILY),
        globalArtists,
        artistPhotos,
        recommendations,
    ) { stats, artists, photos, recommended -> HomeStats(stats.ranked, artists, photos, recommended) }

    private val recentlyPlayed = observeRecentlyPlayed(RecentlyPlayedLimit)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun loadBubbleSongs() {
        if (bubbleLoadJob != null) return
        bubbleLoadJob = viewModelScope.launch(Dispatchers.Default) {
            // The shared crate flow can replay a result assembled before the library scan finished.
            val crates = cratesWithArtwork.first { it.librarySongs == librarySongs.value }
            val history = observeRecentlyPlayed(RecentlyPlayedLimit).first()
            val picks = pickPersonalBubbleSongs(crates, history)
            _bubbleSongs.value = picks

            if (picks.size < BubbleSongLimit) {
                _bubbleSongs.value = (picks + loadBubbleFallbackSongs().shuffled())
                    .distinctBy(Song::id)
                    .take(BubbleSongLimit)
            }
        }
    }

    private suspend fun loadBubbleFallbackSongs(): List<Song> {
        val charts = try {
            loadGlobalSongs()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            emptyList()
        }
        if (charts.isNotEmpty()) return charts.take(12)

        return try {
            searchOnline("popular songs").filterIsInstance<OnlineSearchRow.Track>()
                .map { row -> row.song.copy(albumArtUri = row.thumbUrl ?: row.song.albumArtUri) }
                .distinctBy(Song::id)
                .take(12)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun pickPersonalBubbleSongs(crates: HomeCrates, history: List<Song>): List<Song> {
        val recentIds = history.mapTo(mutableSetOf(), Song::id)
        val sources = listOf(
            crates.likedSongs,
            crates.playlistSongs,
            history,
            crates.librarySongs.filterNot { it.id in recentIds },
        )

        // Give each source a turn before filling the remaining bubbles from the full pool.
        val pickedIds = mutableSetOf<String>()
        val picks = sources.flatMap { songs ->
            songs.distinctBy(Song::id).shuffled().asSequence()
                .filter { pickedIds.add(it.id) }
                .take(BubblePicksPerSource)
                .toList()
        }
        return (picks + sources.flatten().distinctBy(Song::id).shuffled())
            .distinctBy(Song::id)
            .take(BubbleSongLimit)
            .shuffled()
    }

    val uiState: StateFlow<HomeUiState> = combine(
        observePlaybackState(),
        statsWithCharts,
        observeFriends(),
        cratesWithArtwork,
        recentlyPlayed,
    ) { playback, charts, friends, crates, recentSongs ->
        HomeUiState(
            nowSpinning = playback,
            listeningNow = friends.filter { it.isOnline },
            crates = crates.playlists,
            crateArtwork = crates.artwork,
            recentlyPlayed = recentSongs,
            topArtists = topArtists(charts.ranked, charts.photos),
            globalArtists = charts.artists,
            recommendations = charts.recommendations,
        )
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

    fun onBubbleClick(song: Song) {
        val songs = bubbleSongs.value
        val index = songs.indexOfFirst { it.id == song.id }
        if (index >= 0) playQueue(songs, index) else playQueue(listOf(song), 0)
    }

    fun playRecommendedSongs(tracks: List<OnlineSearchRow.Track>, startIndex: Int) {
        if (startIndex in tracks.indices) playQueue(tracks.map(OnlineSearchRow.Track::song), startIndex)
    }

    fun playRecommendedSongNext(song: Song) = playNext(song)

    fun queueRecommendedSong(song: Song) = addToQueue(song)

    /**
     * A tap on the listener's own top artists opens their internet page, the same one a search
     * result does. The library holds only a name, so the channel is looked up from it first; if
     * the search finds no artist, the tap falls back to playing their local songs rather than
     * going dead.
     */
    fun onArtistClick(artist: TopArtist) {
        viewModelScope.launch {
            val match = runCatching { searchOnline(artist.name) }
                .getOrNull()
                ?.filterIsInstance<OnlineSearchRow.Artist>()
                ?.firstOrNull()
            if (match != null) {
                _openArtist.emit(match)
            } else if (artist.songs.isNotEmpty()) {
                playQueue(artist.songs, 0)
            }
        }
    }

    /**
     * Rolls a ranked track list up into ranked artists: one row per credited name, its rank the
     * sum of its tracks' plays, its portrait the cover of the track played most — unless the
     * listener's play came from an internet track, in which case [photos] supplies the channel's
     * own picture and the still is only the fallback while it is missing. Ordered by that total
     * and capped, so the shelf is the leaders rather than everyone who was ever played.
     */
    private fun topArtists(
        ranked: List<SongPlayStats>,
        photos: Map<String, String>,
    ): List<TopArtist> =
        ranked
            .groupBy { it.song.artist }
            .map { (artist, plays) ->
                val byPlays = plays.sortedByDescending { it.playCount }
                val top = byPlays.first().song
                TopArtist(
                    name = artist,
                    artwork = photos[artist]?.let { SongArtwork(songUri = it) } ?: top.artwork,
                    playCount = plays.sumOf { it.playCount },
                    songs = byPlays.map { it.song },
                )
            }
            .sortedByDescending { it.playCount }
            .take(TopArtistsLimit)
}
