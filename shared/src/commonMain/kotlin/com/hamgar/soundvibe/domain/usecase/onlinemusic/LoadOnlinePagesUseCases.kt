package com.hamgar.soundvibe.domain.usecase.onlinemusic

import com.hamgar.soundvibe.domain.model.ArtistSongs
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.repository.OnlineMusicRepository

/**
 * The playable tracks of one online collection — an album, single or playlist — in order.
 *
 * The album screen's own fetch. A search row carries the collection's name and id but not its
 * tracks, so opening the page is what turns the row into a list the player can queue.
 */
class LoadOnlineCollectionUseCase(private val online: OnlineMusicRepository) {
    suspend operator fun invoke(playlistId: String): List<Song> = online.resolveCollection(playlistId)
}

/**
 * The songs an online artist's page leads with, and the fuller list behind them.
 *
 * The artist screen's own fetch. Deliberately the leading songs rather than the whole
 * discography: the shelf is what a tap on the artist is asking for, and the albums around it
 * are separate destinations the search response did not carry. [ArtistSongs.allSongsPlaylistId]
 * hands the album/playlist path the "Show all" door to the whole song list, fetched only when
 * the page offers it and the user takes it.
 */
class LoadOnlineArtistTracksUseCase(private val online: OnlineMusicRepository) {
    suspend operator fun invoke(browseId: String): ArtistSongs = online.resolveArtist(browseId)
}
