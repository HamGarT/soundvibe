package com.hamgar.soundvibe.domain.usecase.library

import com.hamgar.soundvibe.domain.model.AudioFormat
import com.hamgar.soundvibe.domain.model.Song
import kotlin.test.Test
import kotlin.test.assertEquals

private fun song(
    title: String,
    artist: String,
    album: String,
    track: Int? = null,
    albumId: String? = null,
    albumArtUri: String? = null,
) = Song(
    id = "$album/$title",
    uri = "file://$album/$title",
    title = title,
    artist = artist,
    album = album,
    durationMs = 1000,
    format = AudioFormat.MP3,
    sizeBytes = 1000,
    trackNumber = track,
    albumArtUri = albumArtUri,
    albumId = albumId,
)

class AlbumGroupingTest {

    @Test
    fun `tracks crediting different artists stay one album`() {
        val albums = groupIntoAlbums(
            listOf(
                song("One", artist = "Nas", album = "The Blueprint", track = 1),
                song("Two", artist = "Jay-Z feat. Nas", album = "The Blueprint", track = 2),
                song("Three", artist = "Jay-Z", album = "The Blueprint", track = 3),
                song("Four", artist = "Jay-Z", album = "The Blueprint", track = 4),
            ),
        )

        assertEquals(1, albums.size)
        assertEquals(4, albums.single().songs.size)
        // Half the credits are not "Jay-Z" verbatim, but he is still the most credited and
        // clears half the tracks, so the record is his rather than various.
        assertEquals("Jay-Z", albums.single().artist)
    }

    @Test
    fun `case and stray whitespace do not split an album`() {
        val albums = groupIntoAlbums(
            listOf(
                song("One", artist = "Portishead", album = "Dummy", track = 1),
                song("Two", artist = "Portishead", album = " dummy ", track = 2),
                song("Three", artist = "Portishead", album = "Dummy", track = 3),
            ),
        )

        assertEquals(1, albums.size)
        // The label keeps the first track's spelling, not the normalised key.
        assertEquals("Dummy", albums.single().title)
    }

    @Test
    fun `a compilation with no majority artist is various`() {
        val albums = groupIntoAlbums(
            listOf(
                song("One", artist = "A", album = "Now That's What I Call Music"),
                song("Two", artist = "B", album = "Now That's What I Call Music"),
                song("Three", artist = "C", album = "Now That's What I Call Music"),
            ),
        )

        assertEquals("Various artists", albums.single().artist)
    }

    @Test
    fun `untagged files fall back to the platform album id`() {
        val albums = groupIntoAlbums(
            listOf(
                song("One", artist = "A", album = "Unknown album", albumId = "77"),
                song("Two", artist = "B", album = "Unknown album", albumId = "77"),
                song("Three", artist = "C", album = "Unknown album", albumId = "88"),
            ),
        )

        assertEquals(2, albums.size)
        assertEquals(listOf(2, 1), albums.map { it.songs.size }.sortedDescending())
    }

    @Test
    fun `untagged files with no album id fall back to the artist`() {
        val albums = groupIntoAlbums(
            listOf(
                song("One", artist = "A", album = ""),
                song("Two", artist = "A", album = ""),
                song("Three", artist = "B", album = ""),
            ),
        )

        assertEquals(2, albums.size)
    }

    @Test
    fun `tracks are ordered by track number, then title`() {
        val albums = groupIntoAlbums(
            listOf(
                song("Zulu", artist = "A", album = "Rec"),
                song("Second", artist = "A", album = "Rec", track = 2),
                song("Alpha", artist = "A", album = "Rec"),
                song("First", artist = "A", album = "Rec", track = 1),
            ),
        )

        assertEquals(
            listOf("First", "Second", "Alpha", "Zulu"),
            albums.single().songs.map { it.title },
        )
    }

    @Test
    fun `cover comes from the first track that has art`() {
        val albums = groupIntoAlbums(
            listOf(
                song("One", artist = "A", album = "Rec", track = 1),
                song("Two", artist = "A", album = "Rec", track = 2, albumArtUri = "art://rec"),
            ),
        )

        assertEquals("art://rec", albums.single().cover?.albumArtUri)
    }
}
