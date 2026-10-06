package com.hamgar.soundvibe.data.remote.onlinemusic

import com.hamgar.soundvibe.domain.model.AudioFormat
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.http.content.TextContent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class YtMusicApiTest {

    // ---- search parsing ----

    @Test
    fun `search parses titles, artists and video ids`() = runTest {
        val tracks = parseSearchResponse(YtMusicFixtures.searchResponse)

        // Four list rows in the fixture; the artist row has no video id and the last row
        // repeats the first, so both are dropped.
        assertEquals(2, tracks.size)
        assertEquals(
            YtMusicApi.Track(
                videoId = "dQw4w9WgXcQ",
                title = "Get Lucky (feat. Pharrell Williams)",
                artist = "Daft Punk, Pharrell Williams",
            ),
            tracks[0],
        )
    }

    @Test
    fun `search falls back to plain text when a row has no linked artists`() = runTest {
        val tracks = parseSearchResponse(YtMusicFixtures.searchResponse)

        // No UC… links in this row: the type label and separator are stripped from the raw
        // runs, which is what leaves the channel name.
        assertEquals("Some Channel", tracks[1].artist)
        assertEquals("Some Video", tracks[1].title)
    }

    @Test
    fun `search rejects a response with no results section`() = runTest {
        assertFailsWith<YtMusicException> {
            parseSearchResponse("""{"contents": {}}""")
        }
    }

    @Test
    fun `search rejects a body that is not JSON at all`() = runTest {
        assertFailsWith<YtMusicException> {
            parseSearchResponse("<html>404 Not Found</html>")
        }
    }

    // ---- player parsing ----

    @Test
    fun `player picks the highest-bitrate mp4 audio`() = runTest {
        val stream = parsePlayerResponse(YtMusicFixtures.playerResponse)

        // mp4 beats webm regardless of bitrate, then the best mp4 wins: 140 over 139 —
        // and the higher-bitrate webm entry is never considered.
        assertEquals("https://example.com/audio140", stream.url)
        assertEquals(AudioFormat.M4A, stream.format)
        assertEquals(370_000L, stream.durationMs)
    }

    @Test
    fun `player falls back to opus when the upload has no mp4`() = runTest {
        val stream = parsePlayerResponse(YtMusicFixtures.playerOpusOnlyResponse)

        assertEquals("https://example.com/audio251", stream.url)
        assertEquals(AudioFormat.OPUS, stream.format)
        assertEquals(42_000L, stream.durationMs)
    }

    @Test
    fun `player refuses an unplayable video`() = runTest {
        val failure = assertFailsWith<YtMusicException> {
            parsePlayerResponse(YtMusicFixtures.unplayableResponse)
        }
        assertTrue("Video unavailable" in failure.message.orEmpty())
    }

    @Test
    fun `player refuses a response with only ciphered urls`() = runTest {
        assertFailsWith<YtMusicException> {
            parsePlayerResponse(YtMusicFixtures.cipheredResponse)
        }
    }

    // ---- the requests themselves ----

    @Test
    fun `search asks music youtube com as the web client`() = runTest {
        var captured: HttpRequestData? = null
        val api = YtMusicApi(HttpClient(MockEngine { request ->
            captured = request
            respond(YtMusicFixtures.searchResponse, HttpStatusCode.OK, jsonHeaders)
        }))

        val tracks = api.search("daft punk")

        assertEquals(2, tracks.size)
        val request = assertNotNull(captured)
        assertEquals("music.youtube.com", request.url.host)
        assertEquals("Mozilla/5.0", request.headers[HttpHeaders.UserAgent])
        val body = assertNotNull(request.body as? TextContent).text
        assertTrue("\"clientName\":\"WEB_REMIX\"" in body)
        assertTrue("\"query\":\"daft punk\"" in body)
    }

    @Test
    fun `player asks youtube com as the android client`() = runTest {
        var captured: HttpRequestData? = null
        val api = YtMusicApi(HttpClient(MockEngine { request ->
            captured = request
            respond(YtMusicFixtures.playerResponse, HttpStatusCode.OK, jsonHeaders)
        }))

        val stream = api.player("dQw4w9WgXcQ")

        assertEquals("https://example.com/audio140", stream.url)
        val request = assertNotNull(captured)
        assertEquals("www.youtube.com", request.url.host)
        assertEquals(
            "com.google.android.youtube/20.10.38 (Linux; U; Android 14) gzip",
            request.headers[HttpHeaders.UserAgent],
        )
        assertEquals("2", request.headers["X-Goog-Api-Format-Version"])
        val body = assertNotNull(request.body as? TextContent).text
        assertTrue("\"clientName\":\"ANDROID\"" in body)
        assertTrue("\"videoId\":\"dQw4w9WgXcQ\"" in body)
    }

    @Test
    fun `search surfaces a non-200 as an error rather than an empty result`() = runTest {
        val api = YtMusicApi(HttpClient(MockEngine {
            respond("nope", HttpStatusCode.TooManyRequests, jsonHeaders)
        }))

        assertFailsWith<YtMusicException> { api.search("daft punk") }
    }

    private val jsonHeaders = headersOf(HttpHeaders.ContentType, "application/json")
}
