package com.hamgar.soundvibe.data.remote.lyrics

import io.ktor.client.engine.mock.MockRequestHandler
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * SimpMusic through a MockEngine — the two-hop flow above all: a device file searches for
 * its video, then fetches the words under it, and the video ids that fail validation are
 * never fetched at all. The `User-Agent` assertions are a regression lock on the gate that
 * answers 403 to everything else.
 */
class SimpmusicProviderTest {

    /** Every request the engine saw, in order. */
    private val requests = mutableListOf<HttpRequestData>()

    private val paths: List<String> get() = requests.map { it.url.encodedPath }

    private fun simpmusic(handler: MockRequestHandler) =
        SimpmusicProvider(LyricsFixtures.client { request ->
            requests += request
            handler(this, request)
        })

    private val clientAgent = "SimpMusicLyrics/1.0"

    /* ── the happy paths ────────────────────────────────────────────────────── */

    @Test
    fun `an internet track fetches its known video directly and in one call`() = runTest {
        val api = simpmusic { respond(LyricsFixtures.simpmusicGet, HttpStatusCode.OK, LyricsFixtures.jsonHeaders) }

        val result = assertIs<ProviderResult.Found>(
            api.fetch(LyricsQuery(title = "This Is My Kingdom Come", artist = "Demons Running", album = "", durationMs = 210_000L, videoId = "abc123")),
        )

        assertEquals("simpmusic", result.lyrics.source)
        assertEquals("abc123", result.lyrics.videoId)
        assertTrue(result.lyrics.synced!!.contains("[00:10.09] When your days are cold"))
        assertTrue(result.lyrics.plain!!.startsWith("When your days are cold"))

        // One request, straight at the lyrics — the search exists only for songs without a
        // video id — and the gate's own User-Agent on it.
        assertEquals(listOf("/v1/abc123"), paths)
        assertEquals(clientAgent, requests.single().headers[HttpHeaders.UserAgent])
    }

    @Test
    fun `a device file searches for its video first, then fetches the words it found`() = runTest {
        val api = simpmusic { request ->
            when (request.url.encodedPath) {
                "/v1/search" -> respond(LyricsFixtures.simpmusicSearch, HttpStatusCode.OK, LyricsFixtures.jsonHeaders)
                "/v1/Y9SmNz2RofI" -> respond(LyricsFixtures.simpmusicGet, HttpStatusCode.OK, LyricsFixtures.jsonHeaders)
                else -> respond(LyricsFixtures.simpmusicNotFound, HttpStatusCode.NotFound, LyricsFixtures.jsonHeaders)
            }
        }

        val result = assertIs<ProviderResult.Found>(
            api.fetch(LyricsQuery(title = "Demons", artist = "Imagine Dragons", album = "", durationMs = 210_000L)),
        )

        // The right video, in two hops — and the 163-second "Démons" by Dala that the search
        // also returned was validated out rather than fetched.
        assertEquals("Y9SmNz2RofI", result.lyrics.videoId)
        assertEquals(listOf("/v1/search", "/v1/Y9SmNz2RofI"), paths)
        assertEquals("Demons", requests.first().url.parameters["q"])
        assertEquals(clientAgent, requests.first().headers[HttpHeaders.UserAgent])
    }

    @Test
    fun `the search picks the video whose recording matches`() = runTest {
        // Same fixture, different query: now it is the French cover by Dala at 163 seconds
        // that fits, and the pop hit at 210 that must not be fetched.
        val api = simpmusic { request ->
            when (request.url.encodedPath) {
                "/v1/search" -> respond(LyricsFixtures.simpmusicSearch, HttpStatusCode.OK, LyricsFixtures.jsonHeaders)
                else -> respond(LyricsFixtures.simpmusicGet, HttpStatusCode.OK, LyricsFixtures.jsonHeaders)
            }
        }

        api.fetch(LyricsQuery(title = "Démons", artist = "Dala", album = "", durationMs = 163_000L))

        assertEquals(listOf("/v1/search", "/v1/2ZgaxSABdOg"), paths)
    }

    /* ── misses ─────────────────────────────────────────────────────────────── */

    @Test
    fun `a search with nothing in it is a miss and no video is fetched`() = runTest {
        val api = simpmusic { respond(LyricsFixtures.simpmusicSearchEmpty, HttpStatusCode.OK, LyricsFixtures.jsonHeaders) }

        val result = api.fetch(LyricsQuery(title = "Nothing Like This", artist = "Nobody", album = "", durationMs = 180_000L))

        assertIs<ProviderResult.NotFound>(result)
        assertEquals(listOf("/v1/search"), paths)
    }

    @Test
    fun `a video the catalogue does not know is a miss`() = runTest {
        val api = simpmusic { respond(LyricsFixtures.simpmusicNotFound, HttpStatusCode.NotFound, LyricsFixtures.jsonHeaders) }

        val result = api.fetch(LyricsQuery(title = "Some Song", artist = "Some Artist", album = "", durationMs = 180_000L, videoId = "zzz"))

        assertIs<ProviderResult.NotFound>(result)
        assertEquals(listOf("/v1/zzz"), paths)
    }

    @Test
    fun `a success envelope carrying no words is a miss`() = runTest {
        // A 200 whose record has neither plain nor synced text: nothing to show, so the
        // next provider should be asked — the caller must not store an empty document.
        val api = simpmusic { respond(LyricsFixtures.simpmusicGetEmpty, HttpStatusCode.OK, LyricsFixtures.jsonHeaders) }

        val result = api.fetch(LyricsQuery(title = "This Is My Kingdom Come", artist = "Demons Running", album = "", durationMs = 210_000L, videoId = "abc123"))

        assertIs<ProviderResult.NotFound>(result)
    }

    /* ── the gate and the rate limiter ──────────────────────────────────────── */

    @Test
    fun `a rate limit is waited out and the same video asked again`() = runTest {
        // runTest advances virtual time, so the header's one-second wait costs no real one.
        var calls = 0
        val api = simpmusic {
            calls++
            if (calls == 1) {
                respond(
                    LyricsFixtures.simpmusicTooManyRequests,
                    HttpStatusCode.TooManyRequests,
                    headersOf(
                        HttpHeaders.ContentType to listOf("application/json"),
                        "X-Rate-Limit-Retry-After-Seconds" to listOf("1"),
                    ),
                )
            } else {
                respond(LyricsFixtures.simpmusicGet, HttpStatusCode.OK, LyricsFixtures.jsonHeaders)
            }
        }

        val result = api.fetch(LyricsQuery(title = "Some Song", artist = "Some Artist", album = "", durationMs = 180_000L, videoId = "abc123"))

        assertIs<ProviderResult.Found>(result)
        assertEquals(2, calls)
    }

    @Test
    fun `the gate's refusal is a failure and never a not-found`() = runTest {
        // 403 means the client was rejected — usually a wrong User-Agent — which says
        // nothing about whether the song has lyrics. It must not be remembered as a miss,
        // and only one attempt is made: the same UA would be refused again.
        val api = simpmusic { respond(LyricsFixtures.simpmusicForbidden, HttpStatusCode.Forbidden, LyricsFixtures.jsonHeaders) }

        val result = api.fetch(LyricsQuery(title = "Some Song", artist = "Some Artist", album = "", durationMs = 180_000L, videoId = "abc123"))

        val failed = assertIs<ProviderResult.Failed>(result)
        assertTrue(failed.reason.contains("refused"))
        assertEquals(1, requests.size)
    }

    @Test
    fun `a blank title is not worth asking about`() = runTest {
        val api = simpmusic { respond(LyricsFixtures.simpmusicSearchEmpty, HttpStatusCode.OK, LyricsFixtures.jsonHeaders) }

        val result = api.fetch(LyricsQuery(title = "", artist = "Anyone", album = "", durationMs = 0L))

        assertIs<ProviderResult.NotFound>(result)
        assertTrue(requests.isEmpty())
    }
}
