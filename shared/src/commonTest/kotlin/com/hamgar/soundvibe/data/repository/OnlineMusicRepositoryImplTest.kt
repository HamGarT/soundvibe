package com.hamgar.soundvibe.data.repository

import com.hamgar.soundvibe.data.remote.onlinemusic.OnlineStreamResolver
import com.hamgar.soundvibe.data.remote.onlinemusic.YtMusicApi
import com.hamgar.soundvibe.data.remote.onlinemusic.YtMusicFixtures
import com.hamgar.soundvibe.domain.model.AudioFormat
import com.hamgar.soundvibe.domain.model.OnlineSearchRow
import com.hamgar.soundvibe.domain.model.OnlineSearchRowType
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.model.artwork
import com.hamgar.soundvibe.domain.model.isOnline
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OnlineMusicRepositoryImplTest {

    private val repository = OnlineMusicRepositoryImpl(
        YtMusicApi(YtMusicFixtures.client()),
        object : OnlineStreamResolver() {
            override suspend fun resolve(videoId: String): com.hamgar.soundvibe.data.remote.onlinemusic.ResolvedOnlineStream {
                throw UnsupportedOperationException("use YtMusicApi fallback in tests")
            }
        },
    )

    @Test
    fun `search turns track rows into marker songs`() = runTest {
        val row = repository.search("daft punk").first { it is OnlineSearchRow.Track } as OnlineSearchRow.Track

        val song = row.song
        assertTrue(song.isOnline)
        assertEquals("yt:dQw4w9WgXcQ", song.id)
        assertEquals("ytmusic:dQw4w9WgXcQ", song.uri)
        assertEquals("Get Lucky (feat. Pharrell Williams)", song.title)
        assertEquals("Daft Punk, Pharrell Williams", song.artist)
        // The album art stays the big still — full-screen surfaces read it; the row's own
        // thumbnail rides alongside on the row.
        assertEquals(
            "https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg",
            song.albumArtUri,
        )
        assertEquals(song.albumArtUri, song.artwork.songUri)
        // Search knows none of these — they arrive with the stream.
        assertEquals(0L, song.durationMs)
        assertEquals(AudioFormat.OTHER, song.format)
        // The row shows what the chips filter on, not a bare artist name.
        assertEquals(OnlineSearchRowType.SONG, row.type)
        assertEquals("Song · Daft Punk, Pharrell Williams", row.subtitle)
        assertEquals("https://yt3.googleusercontent.com/song120.jpg", row.thumbUrl)
        // Search rows never carry an album *name* (the id hides in a menu item), so the
        // player shows no album line rather than a made-up one.
        assertEquals("", song.album)
    }

    @Test
    fun `search maps albums, playlists and artists to their own row shapes`() = runTest {
        val rows = repository.search("daft punk")

        val album = rows[3] as OnlineSearchRow.Collection
        assertEquals(OnlineSearchRowType.ALBUM, album.type)
        assertEquals("OLAK5uy_testAlbumId", album.playlistId)
        assertEquals("Random Access Memories", album.title)

        val playlist = rows[4] as OnlineSearchRow.Collection
        assertEquals(OnlineSearchRowType.PLAYLIST, playlist.type)
        assertEquals("PLtestPlaylistId", playlist.playlistId)

        val artist = rows[0] as OnlineSearchRow.Artist
        assertEquals("UCRr1xG_2WIDs18a6cIiCxeA", artist.browseId)
        assertEquals("Daft Punk", artist.title)
        // Artists round their avatar — see OnlineSearchRow.isCircleThumb.
        assertTrue(artist.isCircleThumb)
    }

    @Test
    fun `resolveCollection fetches the collection's tracks as marker songs`() = runTest {
        val songs = repository.resolveCollection("OLAK5uy_testAlbumId")

        assertEquals(listOf("yt:zKSsP2084nU", "yt:iNjGNNoUjkk"), songs.map { it.id })
        assertTrue(songs.all { it.isOnline })
        assertEquals("Give Life Back to Music", songs.first().title)
        assertEquals("Daft Punk", songs.first().artist)
        // The album line the player shows comes from the shelf row's own link.
        assertTrue(songs.all { it.album == "Random Access Memories" })
    }

    @Test
    fun `resolveArtist fetches the artist's leading songs and their show-all playlist`() = runTest {
        val result = repository.resolveArtist("UCRr1xG_2WIDs18a6cIiCxeA")

        assertEquals(listOf("yt:J7p4bzqLvCw", "yt:3_g2un5M350"), result.topSongs.map { it.id })
        assertTrue(result.topSongs.all { it.isOnline })
        assertEquals("Blinding Lights", result.topSongs.first().title)
        assertEquals("After Hours", result.topSongs.first().album)
        // Rows the page named no album for keep their blank — nothing is carried across.
        assertEquals("", result.topSongs[1].album)
        assertEquals("OLAK5uy_testAllSongs", result.allSongsPlaylistId)
    }

    @Test
    fun `resolveArtist carries the shelves around the songs`() = runTest {
        val result = repository.resolveArtist("UCRr1xG_2WIDs18a6cIiCxeA")

        assertEquals(listOf("OLAK5uy_afterHours"), result.albums.map { it.playlistId })
        assertEquals(OnlineSearchRowType.ALBUM, result.albums.first().type)
        assertEquals(OnlineSearchRowType.SINGLE, result.singles.first().type)
        assertEquals("yt:4NRXx6U8ABQ", result.videos.first().song.id)
        assertEquals("UCRr1xG_2WIDs18a6cIiCxeA", result.relatedArtists.first().browseId)
        // The "See all" door the page turns into a See-all route.
        assertEquals("albumsParams", result.albumSeeAll?.params)
        assertEquals("Albums", result.albumSeeAll?.title)
    }

    @Test
    fun `resolveArtistSection fetches a shelf's full list`() = runTest {
        val releases = repository.resolveArtistSection("UCG6aD1Xj1h7R793sVbGPfMg", "albumsParams")

        assertEquals(listOf("OLAK5uy_afterHours", "MPREb_starboy"), releases.map { it.playlistId })
        assertEquals("After Hours", releases.first().title)
    }

    @Test
    fun `resolveStream swaps the marker for a live url`() = runTest {
        val song = (repository.search("daft punk").first { it is OnlineSearchRow.Track } as OnlineSearchRow.Track).song

        val resolved = repository.resolveStream(song)

        assertEquals("https://example.com/muxed18", resolved.uri)
        assertEquals(370_000L, resolved.durationMs)
        assertEquals(AudioFormat.M4A, resolved.format)
        // Identity is what the queue and the session record on: resolving must not move it.
        assertEquals(song.id, resolved.id)
        assertEquals(song.title, resolved.title)
    }

    @Test
    fun `resolveStream leaves a local file untouched`() = runTest {
        val local = Song(
            id = "42",
            uri = "content://media/external/audio/media/42",
            title = "Local",
            artist = "Somebody",
            album = "Somewhere",
            durationMs = 1_000L,
            format = AudioFormat.MP3,
            sizeBytes = 16_000L,
        )

        assertFalse(local.isOnline)
        // No request goes out for this one: videoId is null, so the API is never asked.
        assertEquals(local, repository.resolveStream(local))
    }
}
