package com.hamgar.soundvibe.data.remote.lyrics

import com.hamgar.soundvibe.domain.model.AppSettings
import com.hamgar.soundvibe.domain.model.AudioFormat
import com.hamgar.soundvibe.domain.model.LyricsProviderOrder
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.runTest
import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The resolver: which provider is asked when, what is remembered afterwards, and the
 * difference between "the catalogues have no such song" and "this call got no answer" —
 * the distinction the whole negative cache rests on.
 */
class RemoteLyricsFetcherTest {

    /** Provider ids in the order they were actually asked. */
    private val log = mutableListOf<String>()

    private class Fake(
        override val id: String,
        private val log: MutableList<String>,
        private val answer: suspend (LyricsQuery) -> ProviderResult,
    ) : LyricsProvider {
        var calls = 0

        override suspend fun fetch(query: LyricsQuery): ProviderResult {
            log += id
            calls++
            return answer(query)
        }
    }

    private class FakeSettings(initial: AppSettings = AppSettings()) : SettingsRepository {
        private val state = MutableStateFlow(initial)
        override val settings: StateFlow<AppSettings> = state

        override fun update(transform: (AppSettings) -> AppSettings) {
            state.value = transform(state.value)
        }
    }

    private fun lrclib(answer: suspend (LyricsQuery) -> ProviderResult) =
        Fake("lrclib", log, answer)

    private fun simpmusic(answer: suspend (LyricsQuery) -> ProviderResult) =
        Fake("simpmusic", log, answer)

    private fun song(
        id: String = "s1",
        title: String = "22",
        artist: String = "Taylor Swift",
        durationMs: Long = 230_000L,
    ) = Song(
        id = id,
        uri = "content://$id",
        title = title,
        artist = artist,
        album = "Red",
        durationMs = durationMs,
        format = AudioFormat.MP3,
        sizeBytes = 1024L,
    )

    private fun hit(source: String, videoId: String? = null) = ProviderLyrics(
        source = source,
        plain = "It feels like a perfect night",
        synced = "[00:04.62] It feels like a perfect night",
        videoId = videoId,
    )

    private fun plainHit(source: String) = ProviderLyrics(
        source = source,
        plain = "It feels like a perfect night",
    )

    /* ── order ──────────────────────────────────────────────────────────────── */

    @Test
    fun `the preferred provider leads and the other answers when it misses`() = runTest {
        val fetcher = RemoteLyricsFetcher(
            FakeSettings(),
            listOf(lrclib { ProviderResult.NotFound }, simpmusic { ProviderResult.Found(hit("simpmusic")) }),
        )

        val result = fetcher.fetch(song())

        assertEquals("simpmusic", result?.source)
        assertEquals(listOf("lrclib", "simpmusic"), log)
    }

    @Test
    fun `swapping the order asks SimpMusic first and LRCLIB not at all on a hit`() = runTest {
        val fetcher = RemoteLyricsFetcher(
            FakeSettings(AppSettings(lyricsProviderOrder = LyricsProviderOrder.SIMPMUSIC_FIRST)),
            listOf(lrclib { ProviderResult.Found(hit("lrclib")) }, simpmusic { ProviderResult.Found(hit("simpmusic")) }),
        )

        val result = fetcher.fetch(song())

        assertEquals("simpmusic", result?.source)
        assertEquals(listOf("simpmusic"), log)
    }

    /* ── the negative cache ─────────────────────────────────────────────────── */

    @Test
    fun `a song no catalogue has is remembered and not asked about again soon`() = runTest {
        val fetcher = RemoteLyricsFetcher(
            FakeSettings(),
            listOf(lrclib { ProviderResult.NotFound }, simpmusic { ProviderResult.NotFound }),
        )

        assertNull(fetcher.fetch(song()))
        assertEquals(listOf("lrclib", "simpmusic"), log)

        // The album is still being scrolled: nothing is re-asked.
        assertNull(fetcher.fetch(song()))
        assertEquals(listOf("lrclib", "simpmusic"), log)
    }

    @Test
    fun `a remembered miss expires on its own`() = runTest {
        var clock = 0L
        val fetcher = RemoteLyricsFetcher(
            FakeSettings(),
            listOf(lrclib { ProviderResult.NotFound }, simpmusic { ProviderResult.NotFound }),
            now = { clock },
        )

        assertNull(fetcher.fetch(song()))
        assertEquals(2, log.size)

        // Fifteen minutes later the answer is stale — catalogues grow — and the fetch asks
        // all over again.
        clock += 16 * 60 * 1_000L
        assertNull(fetcher.fetch(song()))
        assertEquals(4, log.size)
    }

    @Test
    fun `a failure is never remembered against the song`() = runTest {
        // "Both services were unreachable" is not a fact about the song, and storing it as
        // one would cement an outage as a missing lyric until the app restarted.
        val fetcher = RemoteLyricsFetcher(
            FakeSettings(),
            listOf(lrclib { ProviderResult.Failed("HTTP 503") }, simpmusic { ProviderResult.NotFound }),
        )

        assertNull(fetcher.fetch(song()))
        assertNull(fetcher.fetch(song()))

        assertEquals(listOf("lrclib", "simpmusic", "lrclib", "simpmusic"), log)
    }

    @Test
    fun `a provider that throws fails only its own turn`() = runTest {
        // The contract says implementations report failure rather than throw; if one does
        // anyway, the other must still be asked and the caller must get an answer-shaped
        // answer rather than a crash.
        val fetcher = RemoteLyricsFetcher(
            FakeSettings(),
            listOf(
                lrclib { error("decoder exploded") },
                simpmusic { ProviderResult.Found(hit("simpmusic")) },
            ),
        )

        val result = fetcher.fetch(song())

        assertEquals("simpmusic", result?.source)
        assertEquals(listOf("lrclib", "simpmusic"), log)
    }

    @Test
    fun `cancellation still stops the fetch`() = runTest {
        val fetcher = RemoteLyricsFetcher(
            FakeSettings(),
            listOf(lrclib { throw CancellationException("cancelled") }),
        )

        assertFailsWith<CancellationException> { fetcher.fetch(song()) }
    }

    /* ── the synced upgrade ─────────────────────────────────────────────────── */

    @Test
    fun `a synced request passes over plain-only providers and remembers the miss separately`() = runTest {
        val settings = FakeSettings()
        val fetcher = RemoteLyricsFetcher(
            settings,
            listOf(lrclib { ProviderResult.Found(plainHit("lrclib")) }, simpmusic { ProviderResult.Found(plainHit("simpmusic")) }),
        )

        // Neither has timing, so the answer to "is there a *timed* set?" is no — but the
        // plain bodies did not go unnoticed: both were asked, and the untimed words are
        // not returned as though they satisfied the request.
        assertNull(fetcher.fetch(song(), requireSynced = true))
        assertEquals(listOf("lrclib", "simpmusic"), log)

        // Remembered under the synced key: the next read does not re-ask.
        assertNull(fetcher.fetch(song(), requireSynced = true))
        assertEquals(listOf("lrclib", "simpmusic"), log)

        // While a plain request still consults the catalogues for themselves.
        val plain = assertNotNull(fetcher.fetch(song(), requireSynced = false))
        assertEquals("lrclib", plain.source)
        assertEquals(listOf("lrclib", "simpmusic", "lrclib"), log)
    }

    @Test
    fun `a timed provider found after a plain one satisfies the synced request`() = runTest {
        val fetcher = RemoteLyricsFetcher(
            FakeSettings(),
            listOf(lrclib { ProviderResult.Found(plainHit("lrclib")) }, simpmusic { ProviderResult.Found(hit("simpmusic")) }),
        )

        val result = fetcher.fetch(song(), requireSynced = true)

        assertEquals("simpmusic", result?.source)
        assertTrue(result!!.lines.all { it.isTimed })
    }

    /* ── settings and plumbing ──────────────────────────────────────────────── */

    @Test
    fun `preferring plain drops the timing but keeps the words`() = runTest {
        val fetcher = RemoteLyricsFetcher(
            FakeSettings(AppSettings(lyricsPreferSynced = false)),
            listOf(lrclib { ProviderResult.Found(hit("lrclib")) }),
        )

        val result = fetcher.fetch(song())

        assertFalse(result!!.lines.single().isTimed)
    }

    @Test
    fun `the source and video id travel with the words`() = runTest {
        val fetcher = RemoteLyricsFetcher(
            FakeSettings(),
            listOf(simpmusic { ProviderResult.Found(hit("simpmusic", videoId = "vid123")) }),
        )

        val result = fetcher.fetch(song())

        assertEquals("simpmusic", result?.source)
        assertEquals("vid123", result?.videoId)
    }

    @Test
    fun `a song with no title is not worth asking about`() = runTest {
        val fetcher = RemoteLyricsFetcher(
            FakeSettings(),
            listOf(lrclib { ProviderResult.Found(hit("lrclib")) }),
        )

        assertNull(fetcher.fetch(song(title = "")))
        assertTrue(log.isEmpty())
    }
}
