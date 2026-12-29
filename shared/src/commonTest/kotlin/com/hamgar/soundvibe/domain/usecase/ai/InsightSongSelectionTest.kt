package com.hamgar.soundvibe.domain.usecase.ai

import com.hamgar.soundvibe.domain.model.AudioFormat
import com.hamgar.soundvibe.domain.model.Song
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class InsightSongSelectionTest {
    private val playing = Song("playing", "uri", "Current Track", "Artist", "", 180_000, AudioFormat.MP3, 0)
    private val other = playing.copy(id = "other", title = "Other Track")

    @Test
    fun eligibleActiveSongWinsEvenWithoutLyricsOnAPlayCountTurn() = runTest {
        val lookedUp = mutableListOf<Song>()
        val (song, lyrics) = pickRegularInsightSong(
            listOf(other, playing), playing.id, mapOf(other.id to 5), teaseTurn = true,
        ) {
            lookedUp.add(it)
            if (it == other) "Available text" else null
        }

        assertEquals(playing, song)
        assertNull(lyrics)
        assertEquals(listOf(playing), lookedUp)
    }

    @Test
    fun activeSongCannotBypassRotation() = runTest {
        val (song, _) = pickRegularInsightSong(listOf(other), playing.id, emptyMap(), teaseTurn = false) { null }

        assertEquals(other, song)
    }
}
