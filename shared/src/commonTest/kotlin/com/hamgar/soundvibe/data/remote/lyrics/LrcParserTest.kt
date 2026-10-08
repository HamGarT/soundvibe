package com.hamgar.soundvibe.data.remote.lyrics

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The LRC reading both providers' `syncedLyrics` goes through, pinned against the shapes
 * that occur in the wild rather than against a spec: fraction widths vary, one line may
 * carry several stamps, and metadata lines sit among the timed ones.
 */
class LrcParserTest {

    @Test
    fun `timestamped lines become lines stamped in milliseconds`() {
        val lines = LrcParser.parse(
            """
            [00:04.62] It feels like a perfect night
            [00:07.10] To dress up like hipsters
            """.trimIndent(),
        )

        assertEquals(2, lines.size)
        assertEquals("It feels like a perfect night", lines[0].text)
        assertEquals(4_620L, lines[0].timestampMs)
        assertEquals("To dress up like hipsters", lines[1].text)
        assertEquals(7_100L, lines[1].timestampMs)
        assertTrue(lines.all { it.isTimed })
    }

    @Test
    fun `results come back sorted even when the body is out of order`() {
        val lines = LrcParser.parse(
            """
            [00:50.00] later
            [00:10.00] sooner
            """.trimIndent(),
        )

        assertEquals(listOf("sooner", "later"), lines.map { it.text })
        assertEquals(listOf(10_000L, 50_000L), lines.map { it.timestampMs })
    }

    @Test
    fun `a fraction is read as a fraction of a second at any width`() {
        // One, two and three digits are all seen in the wild; each is a fraction of a
        // second rather than a differently-scaled integer.
        assertEquals(1_500L, LrcParser.parse("[00:01.5] x").single().timestampMs)
        assertEquals(1_550L, LrcParser.parse("[00:01.55] x").single().timestampMs)
        assertEquals(1_555L, LrcParser.parse("[00:01.555] x").single().timestampMs)

        // And a stamp with no fraction at all is whole seconds.
        assertEquals(7_000L, LrcParser.parse("[00:07] x").single().timestampMs)

        // Minutes may run past two digits.
        assertEquals(123 * 60_000L + 45_670L, LrcParser.parse("[123:45.67] x").single().timestampMs)
    }

    @Test
    fun `one line with several stamps becomes one line per stamp`() {
        val lines = LrcParser.parse("[00:10.00][00:50.00]chorus")

        assertEquals(2, lines.size)
        assertEquals(listOf("chorus", "chorus"), lines.map { it.text })
        assertEquals(listOf(10_000L, 50_000L), lines.map { it.timestampMs })
    }

    @Test
    fun `metadata and untimed words drop out of a synced body`() {
        val lines = LrcParser.parse(
            """
            [ar:Taylor Swift]
            [ti:22]
            [offset:500]
            these words carry no stamp
            [00:04.62] and these do
            """.trimIndent(),
        )

        assertEquals(1, lines.size)
        assertEquals("and these do", lines[0].text)
    }

    @Test
    fun `a body with no stamps at all parses to nothing`() {
        // The signal that the "synced" text was not synced — the caller falls back to the
        // plain body rather than showing a document with no timing to highlight against.
        assertTrue(LrcParser.parse("just words\nmore words").isEmpty())
        assertTrue(LrcParser.parse("").isEmpty())
    }

    @Test
    fun `stamp text is trimmed but inner spacing is left alone`() {
        val lines = LrcParser.parse("[00:04.62]   spaced out   \n[00:05.00] two  spaces  here")

        assertEquals("spaced out", lines[0].text)
        assertEquals("two  spaces  here", lines[1].text)
    }

    @Test
    fun `a stamp with nothing after it does not become a line`() {
        // There is no text to show, so an empty body must not become an empty highlight
        // target — the line simply is not there.
        assertEquals(1, LrcParser.parse("[00:04.62]\n[00:05.00] real").size)
    }
}
