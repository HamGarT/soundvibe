package com.hamgar.soundvibe.feature.friends

import com.hamgar.soundvibe.domain.model.OnlineSearchRow
import com.hamgar.soundvibe.domain.model.OnlineSearchRowType
import com.hamgar.soundvibe.domain.model.onlineSong
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ListeningTogetherArtworkTest {
    private val hostSong = onlineSong("host", "Night Drive", "The Arcs")

    private fun result(
        title: String,
        artist: String,
        url: String,
        type: OnlineSearchRowType = OnlineSearchRowType.SONG,
    ) = OnlineSearchRow.Track(
        song = onlineSong(url, title, artist),
        type = type,
        subtitle = artist,
        thumbUrl = url,
    )

    @Test
    fun `uses matching song cover instead of first search result`() {
        val rows = listOf(
            result("Night Drive", "Other Artist", "wrong"),
            result("Night Drive", "The Arcs", "correct"),
        )
        assertEquals("correct", matchingCoverUrl(rows, hostSong))
    }

    @Test
    fun `uses a matching video only when no song matches`() {
        val rows = listOf(
            result("Night Drive", "The Arcs", "video", OnlineSearchRowType.VIDEO),
            result("Another Song", "The Arcs", "other"),
        )
        assertEquals("video", matchingCoverUrl(rows, hostSong))
    }

    @Test
    fun `skips a matching result without artwork`() {
        val rows = listOf(
            result("Night Drive", "The Arcs", ""),
            result("Night Drive", "The Arcs", "cover"),
        )
        assertEquals("cover", matchingCoverUrl(rows, hostSong))
    }

    @Test
    fun `matches a release suffix and uses the standard thumbnail when the row lacks one`() {
        val row = result("Night Drive (Remastered)", "The Arcs", "video-id")
            .copy(thumbUrl = null)
        assertEquals(row.song.albumArtUri, matchingCoverUrl(listOf(row), hostSong))
    }

    @Test
    fun `does not use artwork from a different artist`() {
        assertNull(matchingCoverUrl(listOf(result("Night Drive", "Someone Else", "wrong")), hostSong))
    }
}
