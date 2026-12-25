package com.hamgar.soundvibe.feature.friends

import com.hamgar.soundvibe.domain.model.LyricLine
import kotlin.test.Test
import kotlin.test.assertEquals

class ListeningTogetherLyricsTest {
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
