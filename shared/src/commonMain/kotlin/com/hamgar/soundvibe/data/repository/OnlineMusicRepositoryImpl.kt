package com.hamgar.soundvibe.data.repository

import com.hamgar.soundvibe.data.remote.onlinemusic.OnlineStreamResolver
import com.hamgar.soundvibe.data.remote.onlinemusic.ResolvedOnlineStream
import com.hamgar.soundvibe.data.remote.onlinemusic.YtMusicApi
import com.hamgar.soundvibe.domain.model.ArtistShelfDoor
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
class OnlineMusicRepositoryImpl(
    private val api: YtMusicApi,
    private val streamResolver: OnlineStreamResolver,
) : OnlineMusicRepository {

    override suspend fun search(query: String): List<OnlineSearchRow> =
        api.search(query).mapNotNull { track -> track.toRow() }

    override suspend fun recommendations(): List<OnlineSearchRow> =
        api.browseRecommendations().mapNotNull { track -> track.toRow() }

    override suspend fun relatedSongs(videoId: String): List<Song> =
        api.radio(videoId).mapNotNull { it.toSong() }.filterNot { it.videoId == videoId }

    override suspend fun resolveCollection(playlistId: String): List<Song> =
        api.browseCollectionTracks(playlistId).mapNotNull { track -> track.toSong() }

    override suspend fun resolveArtist(browseId: String): ArtistSongs {
        val page = api.browseArtist(browseId)
        return ArtistSongs(
            topSongs = page.topSongs.mapNotNull { track -> track.toSong() },
            allSongsPlaylistId = page.allSongsPlaylistId,
            albums = page.albums.mapNotNull { it.toCollectionRow(OnlineSearchRowType.ALBUM) },
            singles = page.singles.mapNotNull { it.toCollectionRow(OnlineSearchRowType.SINGLE) },
            videos = page.videos.mapNotNull { it.toTrackRow() },
            relatedArtists = page.relatedArtists.mapNotNull { it.toArtistRow() },
            albumSeeAll = page.albumSeeAll?.toDoor(),
            singleSeeAll = page.singleSeeAll?.toDoor(),
        )
    }

    override suspend fun resolveArtistSection(
        browseId: String,
        params: String?,
    ): List<OnlineSearchRow.Collection> =
        api.browseArtistSection(browseId, params)
            .mapNotNull { it.toCollectionRow(OnlineSearchRowType.ALBUM) }

    override suspend fun globalTopArtists(): List<OnlineSearchRow.Artist> =
        api.browseChartsArtists().mapNotNull { it.toArtistRow() }

    override suspend fun globalTopSongs(): List<Song> =
        api.browseChartsSongs().mapNotNull { it.toSong() }

    override suspend fun resolveStream(song: Song): Song {
        // A local file already carries its own uri — the one path where the "live" part of
        // the contract costs nothing.
        val videoId = song.videoId ?: return song
        // Prefer the player endpoint: it probes each candidate and rejects the adaptive
        // googlevideo URLs that YouTube answers with HTTP 403. NewPipe's extracted URL can
        // look valid but fail only after ExoPlayer starts requesting media data.
        val stream = runCatching {
            api.player(videoId, rejectedUrl = song.uri.takeIf { it.startsWith("https://") }).let { playable ->
                ResolvedOnlineStream(
                    url = playable.url,
                    durationMs = playable.durationMs,
                    format = playable.format,
                    userAgent = playable.userAgent,
                )
            }
        }.getOrElse {
            streamResolver.resolve(videoId)
        }
        return song.copy(
            uri = stream.url,
            durationMs = stream.durationMs,
            format = stream.format,
            streamUserAgent = stream.userAgent,
        )
    }

    override suspend fun resolveStreamFallback(song: Song): Song {
        val videoId = song.videoId ?: return song
        val stream = streamResolver.resolve(videoId)
        return song.copy(
            uri = stream.url,
            durationMs = stream.durationMs,
            format = stream.format,
            streamUserAgent = stream.userAgent,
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

    /** A release card as the collection row that opens its page. */
    private fun YtMusicApi.Track.toCollectionRow(type: OnlineSearchRowType): OnlineSearchRow.Collection? =
        collectionId?.let {
            OnlineSearchRow.Collection(
                playlistId = it,
                type = type,
                title = title,
                subtitle = subtitle,
                thumbUrl = thumbUrl,
            )
        }

    /** A video card as the playable row it is — the same marker song a track row carries. */
    private fun YtMusicApi.Track.toTrackRow(): OnlineSearchRow.Track? = videoId?.let {
        OnlineSearchRow.Track(
            song = onlineSong(videoId = it, title = title, artist = artist),
            type = type,
            subtitle = subtitle,
            thumbUrl = thumbUrl,
        )
    }

    /** A channel card as the artist row that opens its page. */
    private fun YtMusicApi.Track.toArtistRow(): OnlineSearchRow.Artist? =
        artistBrowseId?.let {
            OnlineSearchRow.Artist(
                browseId = it,
                title = title,
                subtitle = subtitle,
                thumbUrl = thumbUrl,
            )
        }

    /** A shelf's "See all" as the domain door the See-all page carries. */
    private fun YtMusicApi.ShelfDoor.toDoor(): ArtistShelfDoor =
        ArtistShelfDoor(browseId = browseId, params = params, title = title)
}
