package com.hamgar.soundvibe.feature.home

import com.hamgar.soundvibe.domain.model.AudioFormat
import com.hamgar.soundvibe.domain.model.PlaybackState
import com.hamgar.soundvibe.domain.model.Playlist
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.model.crateCovers
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * Which crates Home's row shows, in which order, and wearing which cover.
 *
 * The fullest crates lead the row, and the tile wears
 * the newest track that is still in the library. These are the kind of rules that look
 * right on the one library it was written against and quietly stops being right on somebody
 * else's.
 */
class HomeCratesTest {

    private fun song(id: String) = Song(
        id = id,
        uri = "content://$id",
        title = id,
        artist = "artist",
        album = "album",
        durationMs = 1000L,
        format = AudioFormat.MP3,
        sizeBytes = 1024L,
    )

    private fun crate(id: String, vararg songIds: String, seeded: Boolean = false) =
        Playlist(id = id, name = id, songIds = songIds.toList(), isSeeded = seeded)

    @Test
    fun `playing a track does not reorder the row`() {
        val state = HomeUiState(
            crates = listOf(crate("a", "s1"), crate("b", "s2"), crate("c", "s3")),
            nowSpinning = PlaybackState(currentSong = song("s3")),
        )

        assertEquals(listOf("a", "b", "c"), state.visibleCrates.map(Playlist::id))
    }

    @Test
    fun `playing a track outside the visible row does not move its crate`() {
        // Five crates for four slots, and the one playing is the one that would have been cut.
        val state = HomeUiState(
            crates = (1..5).map { crate("c$it", "s$it") },
            nowSpinning = PlaybackState(currentSong = song("s5")),
        )

        assertEquals(listOf("c1", "c2", "c3", "c4"), state.visibleCrates.map(Playlist::id))
    }

    @Test
    fun `nothing playing leaves the order alone`() {
        val state = HomeUiState(crates = listOf(crate("a", "s1"), crate("b", "s2")))

        assertEquals(listOf("a", "b"), state.visibleCrates.map(Playlist::id))
    }

    @Test
    fun `a track in no crate leaves the order alone`() {
        val state = HomeUiState(
            crates = listOf(crate("a", "s1"), crate("b", "s2")),
            nowSpinning = PlaybackState(currentSong = song("loose")),
        )

        assertEquals(listOf("a", "b"), state.visibleCrates.map(Playlist::id))
    }

    @Test
    fun `an empty crate follows filled crates`() {
        val state = HomeUiState(
            crates = listOf(
                crate("seeded-empty", seeded = true),
                crate("seeded-used", "s1", seeded = true),
                crate("mine", "s2"),
            ),
        )

        // Seeded status does not affect the count order.
        assertEquals(listOf("seeded-used", "mine", "seeded-empty"), state.visibleCrates.map(Playlist::id))
    }

    @Test
    fun `fullest crates fill the four home slots first`() {
        val state = HomeUiState(crates = listOf(
            crate("one", "a"),
            crate("three", "a", "b", "c"),
            crate("two", "a", "b"),
            crate("four", "a", "b", "c", "d"),
            crate("five", "a", "b", "c", "d", "e"),
        ))

        assertEquals(listOf("five", "four", "three", "two"), state.visibleCrates.map(Playlist::id))
    }

    @Test
    fun `equal track counts keep their storage order`() {
        val state = HomeUiState(crates = listOf(
            crate("first", "a", "b"),
            crate("second", "c", "d"),
            crate("third", "e"),
        ))

        assertEquals(listOf("first", "second", "third"), state.visibleCrates.map(Playlist::id))
    }

    @Test
    fun `the cover is the last track added`() {
        val library = listOf(song("s1"), song("s2"), song("s3"))
        val covers = crateCovers(listOf(crate("a", "s1", "s2", "s3")), library)

        assertEquals("content://s3", covers.getValue("a").songUri)
    }

    @Test
    fun `a track deleted since hands the cover to the one before it`() {
        val library = listOf(song("s1"), song("s2"))
        val covers = crateCovers(listOf(crate("a", "s1", "s2", "gone")), library)

        assertEquals("content://s2", covers.getValue("a").songUri)
    }

    @Test
    fun `a crate with nothing left in the library has no cover at all`() {
        val covers = crateCovers(listOf(crate("a", "gone"), crate("b")), emptyList())

        assertNull(covers["a"])
        assertNull(covers["b"])
    }
}
