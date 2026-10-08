package com.hamgar.soundvibe.data.repository

import com.hamgar.soundvibe.data.remote.onlinemusic.YtMusicApi
import com.hamgar.soundvibe.domain.model.ArtistSongs
import com.hamgar.soundvibe.domain.model.OnlineSearchRow
import com.hamgar.soundvibe.domain.model.OnlineSearchRowType
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.model.onlineSong
import com.hamgar.soundvibe.domain.model.videoId
import com.hamgar.soundvibe.domain.repository.OnlineMusicRepository

/**
 * [OnlineMusicRepository] over [YtMusicApi] — the only translation this feature needs.
 *
 * Deliberately keeps the moments separate: search shapes rows from what YouTube Music
 * already knows, the two [resolveCollection]/[resolveArtist] calls fetch the tracks a row
 * could only point at, and [resolveStream] fills in what only a player request can. Nothing
 * here stores any of it — no database, no file, no cache beyond Coil's for the artwork — so
 * an online track is exactly as durable as the screen that found it. That is the whole
 * point: `main` is the Play Store build with no internet music, and this branch's feature
 * must leave no residue behind for it to trip over.
 */
class OnlineMusicRepositoryImpl(private val api: YtMusicApi) : OnlineMusicRepository {

    override suspend fun search(query: String): List<OnlineSearchRow> =
        api.search(query).mapNotNull { track -> track.toRow() }

    override suspend fun resolveCollection(playlistId: String): List<Song> =
        api.browsePlaylistTracks(playlistId).mapNotNull { track -> track.toSong() }

    override suspend fun resolveArtist(browseId: String): ArtistSongs {
        val page = api.browseArtistTopTracks(browseId)
        return ArtistSongs(
            topSongs = page.topSongs.mapNotNull { track -> track.toSong() },
            allSongsPlaylistId = page.allSongsPlaylistId,
        )
    }

    override suspend fun resolveStream(song: Song): Song {
        // A local file already carries its own uri — the one path where the "live" part of
        // the contract costs nothing.
        val videoId = song.videoId ?: return song
        val stream = api.player(videoId)
        return song.copy(
            uri = stream.url,
            durationMs = stream.durationMs,
            format = stream.format,
        )
    }

    /** A row as the screen shows it: three shapes, because that is what the response has. */
    private fun YtMusicApi.Track.toRow(): OnlineSearchRow? = when {
        videoId != null -> OnlineSearchRow.Track(
            song = onlineSong(
                videoId = videoId,
                title = title,
                artist = artist,
                album = album,
            ),
            type = type,
            subtitle = subtitle,
            thumbUrl = thumbUrl,
        )

        type == OnlineSearchRowType.ARTIST && artistBrowseId != null -> OnlineSearchRow.Artist(
            browseId = artistBrowseId,
            title = title,
            subtitle = subtitle,
            thumbUrl = thumbUrl,
        )

        collectionId != null -> OnlineSearchRow.Collection(
            playlistId = collectionId,
            type = type,
            title = title,
            subtitle = subtitle,
            thumbUrl = thumbUrl,
        )

        // parseSearchResponse already drops rows without any of the three; this is the belt
        // to that brace, so an unexpected shape disappears rather than becoming a dead tap.
        else -> null
    }

    /** A shelf row as a queue member — the same marker song search rows are built from. */
    private fun YtMusicApi.Track.toSong(): Song? = videoId?.let {
        onlineSong(
            videoId = it,
            title = title,
            artist = artist,
            album = album,
        )
    }
}
