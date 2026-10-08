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
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * LRCLIB through a MockEngine: which call gets made, with what on the wire, and how each
 * answer is classified. The request assertions are half the point — the exact lookup and the
 * search fallback are only useful if the right parameters reach the service, and the
 * descriptive User-Agent is part of that service's contract.
 */
class LrclibProviderTest {

    /** Every request the engine saw, so a test can assert which entry point was taken. */
    private val requests = mutableListOf<HttpRequestData>()

    private fun lrclib(handler: MockRequestHandler) =
        LrclibProvider(LyricsFixtures.client { request ->
            requests += request
            // Receiver passed explicitly: the handler is a lambda with a receiver of its own.
            handler(this, request)
        })

    private val paths: List<String> get() = requests.map { it.url.encodedPath }

    private val userAgent: String
        get() = "Soundvibe/1.0 (https://github.com/HamGarT/soundvibe)"

    /* ── /api/get ───────────────────────────────────────────────────────────── */

    @Test
    fun `an exact hit answers with both bodies and LRCLIB's own User-Agent`() = runTest {
        val api = lrclib { respond(LyricsFixtures.lrclibGetSynced, HttpStatusCode.OK, LyricsFixtures.jsonHeaders) }

        val result = assertIs<ProviderResult.Found>(
            api.fetch(LyricsQuery(title = "22", artist = "Taylor Swift", album = "Red", durationMs = 230_000L)),
        )

        assertEquals("lrclib", result.lyrics.source)
        assertTrue(result.lyrics.synced!!.contains("[00:04.62] It feels like a perfect night"))
        assertTrue(result.lyrics.plain!!.startsWith("It feels like a perfect night"))

        val request = requests.single()
        assertEquals("/api/get", request.url.encodedPath)
        assertEquals(userAgent, request.headers[HttpHeaders.UserAgent])
        assertEquals("22", request.url.parameters["track_name"])
        assertEquals("Taylor Swift", request.url.parameters["artist_name"])
        assertEquals("Red", request.url.parameters["album_name"])
        assertEquals("230", request.url.parameters["duration"])
    }

    @Test
    fun `the file's duration is rounded to whole seconds for the lookup`() = runTest {
        val api = lrclib { respond(LyricsFixtures.lrclibGetSynced, HttpStatusCode.OK, LyricsFixtures.jsonHeaders) }

        api.fetch(LyricsQuery(title = "22", artist = "Taylor Swift", album = "", durationMs = 230_600L))

        // Rounded, not truncated: a 230.6-second file asks for 231. With no album the
        // parameter is left out rather than sent empty.
        val request = requests.single()
        assertEquals("231", request.url.parameters["duration"])
        assertNull(request.url.parameters["album_name"])
    }

    @Test
    fun `an instrumental record is a miss, not a document without words`() = runTest {
        val api = lrclib { request ->
            when (request.url.encodedPath) {
                "/api/get" -> respond(LyricsFixtures.lrclibGetInstrumental, HttpStatusCode.OK, LyricsFixtures.jsonHeaders)
                else -> respond("[]", HttpStatusCode.OK, LyricsFixtures.jsonHeaders)
            }
        }

        val result = api.fetch(LyricsQuery(title = "Intro", artist = "The xx", album = "", durationMs = 127_000L))

        assertIs<ProviderResult.NotFound>(result)
    }

    @Test
    fun `a plain-only record still answers with its words`() = runTest {
        val api = lrclib { respond(LyricsFixtures.lrclibGetPlain, HttpStatusCode.OK, LyricsFixtures.jsonHeaders) }

        val result = assertIs<ProviderResult.Found>(
            api.fetch(LyricsQuery(title = "Weighted Blanket", artist = "Mini Trees", album = "栖", durationMs = 187_000L)),
        )

        assertEquals("lrclib", result.lyrics.source)
        assertNull(result.lyrics.synced)
        assertTrue(result.lyrics.plain!!.contains("I've been keeping to myself"))
    }

    /* ── 404 → search ───────────────────────────────────────────────────────── */

    @Test
    fun `a 404 falls through to the catalogue search`() = runTest {
        val api = lrclib { request ->
            when (request.url.encodedPath) {
                "/api/get" -> respond(LyricsFixtures.lrclibNotFound, HttpStatusCode.NotFound, LyricsFixtures.jsonHeaders)
                else -> respond(LyricsFixtures.lrclibSearch, HttpStatusCode.OK, LyricsFixtures.jsonHeaders)
            }
        }

        val result = assertIs<ProviderResult.Found>(
            api.fetch(LyricsQuery(title = "22", artist = "Taylor Swift", album = "Red (Deluxe)", durationMs = 230_000L)),
        )

        assertEquals(listOf("/api/get", "/api/search"), paths)
        assertEquals("22", requests[1].url.parameters["track_name"])
        // The search is paced with the same descriptive agent as the lookup.
        assertEquals(userAgent, requests[1].headers[HttpHeaders.UserAgent])
        assertTrue(result.lyrics.synced != null)
    }

    @Test
    fun `search keeps the record closest to the file's duration`() = runTest {
        // The fixture's three rows are 231 s (a second off), 4 s (index junk) and 486 s (a
        // different cut). Only the first fits the window, and it is the one that must win.
        val api = lrclib { request ->
            when (request.url.encodedPath) {
                "/api/get" -> respond(LyricsFixtures.lrclibNotFound, HttpStatusCode.NotFound, LyricsFixtures.jsonHeaders)
                else -> respond(LyricsFixtures.lrclibSearch, HttpStatusCode.OK, LyricsFixtures.jsonHeaders)
            }
        }

        val result = assertIs<ProviderResult.Found>(
            api.fetch(LyricsQuery(title = "22", artist = "Taylor Swift", album = "", durationMs = 230_000L)),
        )

        // The 231-second row's body — not the junk 4-second one, which also matches on title
        // and artist and would otherwise be taken at face value.
        val synced = assertNotNull(result.lyrics.synced)
        assertTrue(synced.contains("[00:04.62] It feels like a perfect night"))
        assertTrue(synced.contains("[00:07.10] To dress up like hipsters"))
    }

    @Test
    fun `a get response whose duration is junk is refused and search decides instead`() = runTest {
        // The live index really does carry rows stamped 4 seconds for a 230-second song.
        val junkDuration = """
            {"id":1,"trackName":"22","artistName":"Taylor Swift","duration":4.0,
             "plainLyrics":"It feels like a perfect night"}
        """.trimIndent()

        val api = lrclib { request ->
            when (request.url.encodedPath) {
                "/api/get" -> respond(junkDuration, HttpStatusCode.OK, LyricsFixtures.jsonHeaders)
                else -> respond(LyricsFixtures.lrclibSearch, HttpStatusCode.OK, LyricsFixtures.jsonHeaders)
            }
        }

        val result = assertIs<ProviderResult.Found>(
            api.fetch(LyricsQuery(title = "22", artist = "Taylor Swift", album = "", durationMs = 230_000L)),
        )

        assertTrue(result.lyrics.synced != null)
        assertEquals(listOf("/api/get", "/api/search"), paths)
    }

    @Test
    fun `search rows that fit none of the query's recording are not taken`() = runTest {
        // Every row in the fixture is over a minute away from this file's length: title and
        // artist match, duration does not, and duration is what separates the recordings.
        val api = lrclib { request ->
            when (request.url.encodedPath) {
                "/api/get" -> respond(LyricsFixtures.lrclibNotFound, HttpStatusCode.NotFound, LyricsFixtures.jsonHeaders)
                else -> respond(LyricsFixtures.lrclibSearch, HttpStatusCode.OK, LyricsFixtures.jsonHeaders)
            }
        }

        val result = api.fetch(LyricsQuery(title = "22", artist = "Taylor Swift", album = "", durationMs = 100_000L))

        assertIs<ProviderResult.NotFound>(result)
    }

    @Test
    fun `without an artist the search is asked directly`() = runTest {
        // /api/get requires an artist, so a file that has none skips the exact lookup
        // rather than asking a question the service will refuse.
        val api = lrclib { respond(LyricsFixtures.lrclibSearch, HttpStatusCode.OK, LyricsFixtures.jsonHeaders) }

        val result = api.fetch(LyricsQuery(title = "22", artist = "", album = "", durationMs = 230_000L))

        assertIs<ProviderResult.Found>(result)
        assertEquals(listOf("/api/search"), paths)
    }

    /* ── failures stay failures ─────────────────────────────────────────────── */

    @Test
    fun `a rate limit is a failure and never a not-found`() = runTest {
        // NotFound is remembered against the song; a 429 is not an answer about it. The
        // search must not run either — this call did not get an answer, and the resolver
        // should be the one to move on.
        val api = lrclib { respond("slow down", HttpStatusCode.TooManyRequests, headersOf(HttpHeaders.ContentType, "text/plain")) }

        val result = api.fetch(LyricsQuery(title = "22", artist = "Taylor Swift", album = "", durationMs = 230_000L))

        assertIs<ProviderResult.Failed>(result)
        assertEquals(1, requests.size)
    }

    @Test
    fun `a blank title is not worth asking about`() = runTest {
        val api = lrclib { respond("[]", HttpStatusCode.OK, LyricsFixtures.jsonHeaders) }

        val result = api.fetch(LyricsQuery(title = "  ", artist = "Anyone", album = "", durationMs = 0L))

        assertIs<ProviderResult.NotFound>(result)
        assertTrue(requests.isEmpty())
    }
}
