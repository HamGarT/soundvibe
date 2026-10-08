package com.hamgar.soundvibe.data.remote.lyrics

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The matcher that decides whether a provider's record *is* this file's recording, and the
 * adapter that turns an accepted record into the app's document.
 *
 * Both are judged against the mistakes the live catalogues actually make — junk durations,
 * fuzzy titles, another cut of the same song — because a matcher that is only tested against
 * well-formed records will happily save a concert recording over a studio one.
 */
class LyricsMatchTest {

    private val query = LyricsQuery(
        title = "22",
        artist = "Taylor Swift",
        album = "Red",
        durationMs = 230_000L,
    )

    /* ── candidateMatches ───────────────────────────────────────────────────── */

    @Test
    fun `the right recording matches despite case and a small duration gap`() {
        assertTrue(candidateMatches(query, title = "22", artist = "TAYLOR SWIFT", durationMs = 230_500L))
        assertTrue(candidateMatches(query, title = "22", artist = "Taylor Swift", durationMs = 228_500L))
    }

    @Test
    fun `a different song does not match`() {
        assertFalse(candidateMatches(query, title = "23", artist = "Taylor Swift", durationMs = 230_000L))
        assertFalse(candidateMatches(query, title = "22", artist = "Ed Sheeran", durationMs = 230_000L))

        // Another cut of the same title: the live index holds live versions alongside the
        // album track, and two and a half minutes apart is not the same recording.
        assertFalse(candidateMatches(query, title = "22", artist = "Taylor Swift", durationMs = 486_000L))
    }

    @Test
    fun `the duration window is two seconds wide at most`() {
        assertTrue(candidateMatches(query, title = "22", artist = "Taylor Swift", durationMs = 232_000L))
        assertFalse(candidateMatches(query, title = "22", artist = "Taylor Swift", durationMs = 232_001L))
    }

    @Test
    fun `an unknown duration skips that check rather than failing everything`() {
        // durationMs is 0 only when the file genuinely does not know its length; refusing
        // every record then would leave such a song with no lyrics at all.
        val noDuration = query.copy(durationMs = 0L)

        assertTrue(candidateMatches(noDuration, title = "22", artist = "Taylor Swift", durationMs = 486_000L))
        assertTrue(candidateMatches(noDuration, title = "22", artist = "Taylor Swift", durationMs = 4_000L))
    }

    @Test
    fun `titles match by containment so a parenthetical does not break them`() {
        assertTrue(titleMatches("22", "22 (Taylor's Version)"))
        assertTrue(titleMatches("Weighted Blanket", "Weighted Blanket - Live"))
        assertFalse(titleMatches("22", "23"))
        assertFalse(titleMatches("Demons", "Unwell"))
    }

    @Test
    fun `folding ignores case and diacritics`() {
        assertTrue(titleMatches("demons", "Démons"))
        assertTrue(artistMatches("Beyoncé", "BEYONCE"))
        assertTrue(titleMatches("señorita", "Senorita"))

        // And a different word is still different once the accents come off.
        assertFalse(artistMatches("Dala", "Imagine Dragons"))
    }

    @Test
    fun `an ampersand reads as the word it stands for`() {
        assertTrue(artistMatches("Simon & Garfunkel", "Simon and Garfunkel"))
        assertTrue(artistMatches("Simon and Garfunkel", "Simon & Garfunkel"))
    }

    @Test
    fun `a missing artist on the query skips that half rather than failing everything`() {
        // Files genuinely lack the tag; refusing every record for one would leave the song
        // with no lyrics at all.
        val artistless = query.copy(artist = "")

        assertTrue(candidateMatches(artistless, title = "22", artist = "Whoever", durationMs = 230_000L))
    }

    /* ── toLyrics ───────────────────────────────────────────────────────────── */

    @Test
    fun `a synced body becomes timed lines and wins by default`() {
        val lyrics = ProviderLyrics(
            source = "lrclib",
            plain = "It feels like a perfect night",
            synced = "[00:04.62] It feels like a perfect night",
        ).toLyrics(songId = "s1")

        assertEquals(1, lyrics.lines.size)
        assertEquals(4_620L, lyrics.lines[0].timestampMs)
        assertEquals("It feels like a perfect night", lyrics.lines[0].text)
    }

    @Test
    fun `preferring plain drops the timing but keeps the words`() {
        val lyrics = ProviderLyrics(
            source = "lrclib",
            plain = "first line\nsecond line",
            synced = "[00:04.62] first line\n[00:07.10] second line",
        ).toLyrics(songId = "s1", preferSynced = false)

        assertEquals(listOf("first line", "second line"), lyrics.lines.map { it.text })
        assertTrue(lyrics.lines.none { it.isTimed })
    }

    @Test
    fun `an unusable synced body falls back to the plain one`() {
        // Some records put untimed words in the synced field; parsing yields nothing and
        // the plain body is what lands — a document with words is better than none.
        val lyrics = ProviderLyrics(
            source = "lrclib",
            plain = "these are the words",
            synced = "these are the same words with no stamps",
        ).toLyrics(songId = "s1")

        assertEquals(1, lyrics.lines.size)
        assertEquals("these are the words", lyrics.lines[0].text)
        assertFalse(lyrics.lines[0].isTimed)
    }

    @Test
    fun `plain text becomes one untimed line per non-blank line`() {
        val lyrics = ProviderLyrics(
            source = "simpmusic",
            plain = "first\n\n   \nsecond\n",
        ).toLyrics(songId = "s1")

        assertEquals(listOf("first", "second"), lyrics.lines.map { it.text })
        assertTrue(lyrics.lines.none { it.isTimed })
    }

    @Test
    fun `nothing at all yields an empty document rather than an exception`() {
        val lyrics = ProviderLyrics(source = "lrclib").toLyrics(songId = "s1")

        assertEquals("s1", lyrics.songId)
        assertTrue(lyrics.lines.isEmpty())
    }
}
