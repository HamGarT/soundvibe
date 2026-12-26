package com.hamgar.soundvibe.feature.friends

import com.hamgar.soundvibe.domain.model.LyricLine
import kotlin.test.Test
import kotlin.test.assertEquals

class ListeningTogetherLyricsTest {
    @Test
    fun `lyrics keep moving through a missed presence heartbeat`() {
        assertEquals(41_000L, estimateListeningPosition(10_000L, 31_000L, true, 60_000L))
        assertEquals(60_000L, estimateListeningPosition(10_000L, 90_000L, true, 60_000L))
        assertEquals(10_000L, estimateListeningPosition(10_000L, 31_000L, false, 60_000L))
        assertEquals(60_000L, estimateListeningPosition(60_000L, 90_000L, false, 60_000L))
        // A fresh snapshot after a backward seek starts a new estimate at the new position.
        assertEquals(4_500L, estimateListeningPosition(4_000L, 500L, true, 60_000L))
    }

    @Test
    fun `fresh host position moves timed lyrics after a seek`() {
        val lines = listOf(LyricLine(10_000L, "first"), LyricLine(120_000L, "later"))
        val position = estimateListeningPosition(120_000L, 500L, true, 240_000L)

        assertEquals(120_500L, position)
        assertEquals(1, activeTimedLineIndex(lines, position))
    }

    @Test
    fun `follows timed lines and ignores untimed lines`() {
        val lines = listOf(
            LyricLine(1_000L, "first"),
            LyricLine(LyricLine.NO_TIMESTAMP, "untimed"),
            LyricLine(2_500L, "second"),
        )

        assertEquals(-1, activeTimedLineIndex(lines, 999L))
        assertEquals(0, activeTimedLineIndex(lines, 1_000L))
        assertEquals(0, activeTimedLineIndex(lines, 2_499L))
        assertEquals(2, activeTimedLineIndex(lines, 2_500L))
    }
}
