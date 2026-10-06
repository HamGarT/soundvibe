package com.hamgar.soundvibe.domain.repository

import com.hamgar.soundvibe.domain.model.Song

/**
 * Internet music, as the app sees it: something to search, and a way to make a result playable.
 *
 * Deliberately narrow. Downloading, caching, libraries of online tracks, playlists that mix
 * local and remote — none of that exists here; this is the seam the search screen needs and
 * nothing more. The alternative shape (an "online library" mirroring MusicLibraryRepository)
 * was rejected until the feature proves it is worth the surface: [Song] already flows through
 * every consumer, so results can be played, queued and shown by the code that exists.
 */
interface OnlineMusicRepository {

    /**
     * Search results for [query], most relevant first. Empty when nothing matches.
     *
     * Carries no duration or file facts: YouTube's search response does not include them, and
     * resolving them per result would be a request per row. They arrive with [resolveStream].
     *
     * @throws Exception when the network or the upstream fails — the screen decides how to
     * say so, this only decides that it did.
     */
    suspend fun search(query: String): List<Song>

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
}
