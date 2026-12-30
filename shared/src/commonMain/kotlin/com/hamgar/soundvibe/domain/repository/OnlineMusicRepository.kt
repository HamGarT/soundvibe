package com.hamgar.soundvibe.domain.repository

import com.hamgar.soundvibe.domain.model.OnlineSearchRow
import com.hamgar.soundvibe.domain.model.ArtistSongs
import com.hamgar.soundvibe.domain.model.Song

/**
 * Internet music, as the app sees it: something to search, and a way to make a result playable.
 *
 * Deliberately narrow. Downloading, caching, libraries of online tracks, playlists that mix
 * local and remote — none of that exists here; this is the seam the search screen needs and
 * nothing more. The alternative shape (an "online library" mirroring MusicLibraryRepository)
 * was rejected until the feature proves it is worth the surface: [Song] already flows through
 * every consumer, so a result that *is* a track can be played, queued and shown by the code
 * that exists — and the results that are not tracks ([OnlineSearchRow.Collection],
 * [OnlineSearchRow.Artist]) stay what they are until [resolveCollection] or [resolveArtist]
 * turns them into one.
 */
interface OnlineMusicRepository {

    /**
     * Search results for [query], most relevant first. Empty when nothing matches.
     *
     * A row carries no duration or file facts: YouTube's search response does not include
     * them, and resolving them per result would be a request per row. They arrive with
     * [resolveStream]; collection and artist rows resolve their tracks on tap through
     * [resolveCollection] and [resolveArtist].
     *
     * @throws Exception when the network or the upstream fails — the screen decides how to
     * say so, this only decides that it did.
     */
    suspend fun search(query: String): List<OnlineSearchRow>

    /** The songs and collections YouTube Music recommends to its guest Home feed. */
    suspend fun recommendations(): List<OnlineSearchRow>

    suspend fun relatedSongs(videoId: String): List<Song>

    /**
     * The tracks of an album, single or playlist, in the order the collection lists them.
     *
     * The one extra round trip a collection row implies: search knows a collection's name and
     * id but not its tracks, so the queue a tap builds is fetched at tap time rather than
     * carried around per result.
     *
     * @param playlistId the collection's own id (`OLAK5uy…` for albums, `PL…` for playlists).
     * @throws Exception when the network or the upstream fails, or the id is not a collection.
     */
    suspend fun resolveCollection(playlistId: String): List<Song>

    /**
     * The songs an artist's page leads with, and the fuller list behind them.
     *
     * The leading shelf is enough for a tap on an artist row to start hearing them; the
     * [ArtistSongs.allSongsPlaylistId] names the auto-playlist "Show all" opens, which is the
     * whole song list behind the preview. Deliberately not the whole discography in one call,
     * which would be a shelf per album and a browse per shelf.
     *
     * @param browseId the artist's channel id (`UC…`).
     * @throws Exception when the network or the upstream fails, or the channel has no songs.
     */
    suspend fun resolveArtist(browseId: String): ArtistSongs

    /**
     * The fuller list behind an artist shelf's "See all" — its albums or singles.
     *
     * The shelf header named the [browseId] and opaque [params] a section request needs;
     * this is the round trip that turns them into the list, parsed with the same shape the
     * shelf's own cards have.
     *
     * @throws Exception when the network or the upstream fails, or the section cannot be read.
     */
    suspend fun resolveArtistSection(browseId: String, params: String?): List<OnlineSearchRow.Collection>

    /**
     * The artists on YouTube Music's worldwide charts, most popular first.
     *
     * The one online read that is neither a search nor a tap's follow-up: Home shows it beside
     * the listener's own artists. Empty when the charts answer carries no artists shelf.
     *
     * @throws Exception when the network or the upstream fails.
     */
    suspend fun globalTopArtists(): List<OnlineSearchRow.Artist>

    suspend fun globalTopSongs(): List<Song>

    /**
     * A copy of [song] whose [Song.uri] is a live stream URL the players can open.
     *
     * Stream URLs expire after a few hours, so this runs at play time rather than when the
     * search came back — a queue built from results plays correctly even hours later, each
     * track resolving as it is reached. A local song is returned unchanged, which makes this
     * the one entry point both kinds of track can share.
     *
     * @throws Exception when the track cannot be resolved (offline, blocked, removed).
     */
    suspend fun resolveStream(song: Song): Song

    /** Resolve through the platform extractor after the player's first URL is refused. */
    suspend fun resolveStreamFallback(song: Song): Song
}
