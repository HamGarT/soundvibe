package com.hamgar.soundvibe.data.repository

import com.hamgar.soundvibe.data.remote.onlinemusic.YtMusicApi
import com.hamgar.soundvibe.data.remote.onlinemusic.YtMusicFixtures
import com.hamgar.soundvibe.domain.model.AudioFormat
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.model.artwork
import com.hamgar.soundvibe.domain.model.isOnline
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OnlineMusicRepositoryImplTest {

    private val repository = OnlineMusicRepositoryImpl(YtMusicApi(YtMusicFixtures.client()))

    @Test
    fun `search turns results into marker songs`() = runTest {
        val song = repository.search("daft punk").first()

        assertTrue(song.isOnline)
        assertEquals("yt:dQw4w9WgXcQ", song.id)
        assertEquals("ytmusic:dQw4w9WgXcQ", song.uri)
        assertEquals("Get Lucky (feat. Pharrell Williams)", song.title)
        assertEquals("Daft Punk, Pharrell Williams", song.artist)
        // The thumbnail, not a file: it is what the artwork getter hands the loader.
        assertEquals(
            "https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg",
            song.albumArtUri,
        )
        assertEquals(song.albumArtUri, song.artwork.songUri)
        // Search knows none of these — they arrive with the stream.
        assertEquals(0L, song.durationMs)
        assertEquals(AudioFormat.OTHER, song.format)
    }

    @Test
    fun `resolveStream swaps the marker for a live url`() = runTest {
        val song = repository.search("daft punk").first()

        val resolved = repository.resolveStream(song)

        assertEquals("https://example.com/audio140", resolved.uri)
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
