package com.hamgar.soundvibe.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hamgar.soundvibe.domain.model.OnlineSearchRow
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.model.SongArtwork
import com.hamgar.soundvibe.domain.model.SongPlayStats
import com.hamgar.soundvibe.domain.model.StatsPeriod
import com.hamgar.soundvibe.domain.model.TopArtist
import com.hamgar.soundvibe.domain.model.artwork
import com.hamgar.soundvibe.domain.model.crateCovers
import com.hamgar.soundvibe.domain.usecase.library.ObserveSongsUseCase
import com.hamgar.soundvibe.domain.usecase.onlinemusic.LoadGlobalArtistsUseCase
import com.hamgar.soundvibe.domain.usecase.onlinemusic.ObserveOnlineTracksUseCase
import com.hamgar.soundvibe.domain.usecase.onlinemusic.SearchOnlineUseCase
import com.hamgar.soundvibe.domain.usecase.stats.ObserveRecentlyPlayedUseCase
import com.hamgar.soundvibe.domain.usecase.playback.ObservePlaybackStateUseCase
import com.hamgar.soundvibe.domain.usecase.playback.PlayQueueUseCase
import com.hamgar.soundvibe.domain.usecase.playlist.ObservePlaylistsUseCase
import com.hamgar.soundvibe.domain.usecase.social.ObserveFriendsUseCase
import com.hamgar.soundvibe.domain.usecase.stats.ObserveListeningStatsUseCase
import com.hamgar.soundvibe.domain.usecase.stats.RecordPlayUseCase
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlin.random.Random

/** Composes the five Home shortcuts from data other screens already own — Home has no
 *  state of its own beyond what it borrows.
 *
 *  [HomeUiState.recentlyPlayed] is a placeholder (first N of the library, not actually
 *  ordered by recency) until [com.hamgar.soundvibe.domain.repository.ListeningStatsRepository]
 *  exposes ordered play history rather than just per-period aggregates. */

//A ViewModel is an object whose job is to hold and manage the UI's data.
/** Tracks the "Recently played" carousel shows, three to a page. */
private const val RecentlyPlayedLimit = 12

/** Portraits the "Top artists" shelf holds. */
private const val TopArtistsLimit = 10

class HomeViewModel(
    observePlaybackState: ObservePlaybackStateUseCase,
    private val observeListeningStats: ObserveListeningStatsUseCase,
    observeFriends: ObserveFriendsUseCase,
    observePlaylists: ObservePlaylistsUseCase,
    observeSongs: ObserveSongsUseCase,
    observeOnlineTracks: ObserveOnlineTracksUseCase,
    observeRecentlyPlayed: ObserveRecentlyPlayedUseCase,
    loadGlobalArtists: LoadGlobalArtistsUseCase,
    private val searchOnline: SearchOnlineUseCase,
    private val playQueue: PlayQueueUseCase,
) : ViewModel() {

    private val bubbleSeed = Random.nextInt()

    /**
     * YouTube Music's worldwide chart artists, fetched once when Home is built.
     *
     * A one-shot load rather than an observed flow: the charts are not the app's data, so
     * there is nothing to keep a subscription open for. A failed fetch leaves the shelf empty
     * and silent — it is a bonus beside the listener's own artists, not a reason to show an
     * error over the whole page.
     */
    private val globalArtists = MutableStateFlow<List<OnlineSearchRow.Artist>>(emptyList())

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
        resolveOnlineArtistPhotos()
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

    //Remember when we talked about the ViewModel being the brain?
    //The UI needs a way to know when the brain changes.
    //That's what StateFlow is.
    //Instead of forcing your app to manually check for updates every time a user gets a new friend online,
    // plays a song, or changes their playlist, this setup connects 5 real-time data pipes directly into the blender.
    // Whenever anything inside one of those pipes changes, the blender automatically mixes a fresh batch of display data
    // (HomeUiState) and sends it straight to the screen.
    //The combine function sits there watching all 5 streams at once. As soon as any single one updates, it grabs the newest values from all 5 and packages them cleanly into your HomeUiState.
    /**
     * The crates, and the cover each of them wears, from one collection of both sources.
     *
     * One combine rather than two arms of the outer one, so a crate and its cover are always
     * the same age: read separately, a crate added to a moment ago could arrive next to a
     * cover map that has not heard of it yet, and the tile would flash its flat colour before
     * settling on the picture.
     *
     * The covers resolve against the library *and* the online snapshot store: a crate ends on
     * the last track added to it, which may be an internet track the library has never heard
     * of. Its art lives in the store, so both lists go in.
     */
    private val cratesWithCovers = combine(
        observePlaylists(),
        observeSongs(),
        observeOnlineTracks(),
    ) { crates, songs, onlineTracks ->
        Triple(crates, crateCovers(crates, songs + onlineTracks), songs)
    }

    /**
     * The listener's stats paired with the chart artists and the resolved artist photos, so the
     * two artist shelves are built from one emission. Folded together rather than added as extra
     * arms of the outer combine because the typed `combine` stops at five streams.
     */
    private val statsWithGlobalArtists = combine(
        observeListeningStats(StatsPeriod.DAILY),
        globalArtists,
        artistPhotos,
    ) { stats, artists, photos -> Triple(stats, artists, photos) }

    val uiState: StateFlow<HomeUiState> = combine(  //a StateFlow is observable. It says:  "Here's my current value, and I'll notify you whenever it changes. Whenever the ViewModel updates the state, everyone listening immediately receives the new value."
        //These 5 streams bring in live data from different parts of your app:
        observePlaybackState(),
        statsWithGlobalArtists, // combine() says: "Whenever any of these streams changes, build a new HomeUiState."
        observeFriends(),
        cratesWithCovers,
        observeRecentlyPlayed(RecentlyPlayedLimit),
    ) { playback, statsAndArtists, friends, crates, recentlyPlayed -> //{ ... -> is just receiving the latest value from each stream.
        val (stats, globalArtistsNow, photos) = statsAndArtists
        val (playlists, covers, librarySongs) = crates
        HomeUiState(
            nowSpinning = playback,
            topSongs = stats.ranked.take(5),
            listeningNow = friends.filter { it.isOnline },
            crates = playlists,
            crateCovers = covers,
            recentlyPlayed = recentlyPlayed,
            bubbleSongs = (recentlyPlayed.take(3) + librarySongs.sortedBy { it.id.hashCode() xor bubbleSeed })
                .distinctBy(Song::id)
                .take(6),
            topArtists = topArtists(stats.ranked, photos),
            globalArtists = globalArtistsNow,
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

    fun onBubbleClick(song: Song) {
        val songs = uiState.value.bubbleSongs
        playQueue(songs, songs.indexOfFirst { it.id == song.id }.coerceAtLeast(0))
    }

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
