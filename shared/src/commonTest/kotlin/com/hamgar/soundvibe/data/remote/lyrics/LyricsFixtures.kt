package com.hamgar.soundvibe.data.remote.lyrics

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandler
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

/**
 * Shapes as the two services answer them today, captured 2026-10-08 against the live APIs
 * and then trimmed — lyric text shortened, ids and field sets kept exactly.
 *
 * The shapes are the contract: the wrapper nesting, the singular `plainLyric` on one side and
 * the plural `plainLyrics` on the other, where a video id lives, and the bodies the error
 * statuses carry. Both providers and the resolver are pinned against these, so a refactor
 * that decodes differently still has to land on the same answers — and an upstream change
 * that breaks one fails here rather than as a blank Lyrics tab.
 *
 * Nothing here may contain a contributor's identity: SimpMusic's payload carries
 * `contributor` and `contributorEmail`, and those fields are deliberately absent from the
 * DTOs as well as from these fixtures.
 */
internal object LyricsFixtures {

    val jsonHeaders: Headers = headersOf(HttpHeaders.ContentType, "application/json")

    /* ── LRCLIB ─────────────────────────────────────────────────────────────── */

    /**
     * `/api/get` for a real recording: both lyric bodies present, `instrumental` false and
     * `hasWordSync` false (LRCLIB's word-level flag — the app never reads it, but the field
     * is part of the shape and its absence would be a change worth noticing).
     */
    val lrclibGetSynced = """
        {
          "id": 5,
          "name": "22",
          "trackName": "22",
          "artistName": "Taylor Swift",
          "albumName": "Red",
          "duration": 230.0,
          "instrumental": false,
          "hasWordSync": false,
          "plainLyrics": "It feels like a perfect night\nTo dress up like hipsters\nAnd make fun of our exes\nAh-ah, ah-ah",
          "syncedLyrics": "[00:04.62] It feels like a perfect night\n[00:07.10] To dress up like hipsters\n[00:09.59] And make fun of our exes\n[00:11.96] Ah-ah, ah-ah",
          "lyricsfile": "version: '1.0'\nmetadata:\n  title: '22'\n  artist: Taylor Swift\n  album: Red\n  duration_ms: 230000\nlines:\n- text: It feels like a perfect night\n  start_ms: 4620\n  end_ms: 7100"
        }
    """.trimIndent()

    /** A record with no `syncedLyrics` key at all — the plain-only path. */
    val lrclibGetPlain = """
        {
          "id": 42,
          "name": "Weighted Blanket",
          "trackName": "Weighted Blanket",
          "artistName": "Mini Trees",
          "albumName": "栖",
          "duration": 187.0,
          "instrumental": false,
          "hasWordSync": false,
          "plainLyrics": "I've been keeping to myself\nBuilding up a wall of books"
        }
    """.trimIndent()

    /** Words-free by declaration rather than by absence. */
    val lrclibGetInstrumental = """
        {
          "id": 9,
          "name": "Intro",
          "trackName": "Intro",
          "artistName": "The xx",
          "albumName": "xx",
          "duration": 127.0,
          "instrumental": true,
          "hasWordSync": false
        }
    """.trimIndent()

    val lrclibNotFound =
        """{"message":"Failed to find specified track","name":"TrackNotFound","statusCode":404}"""

    /**
     * `/api/search` — an array, `limit` ignored by the server (it answered twenty when asked
     * for two, and every row carries full lyric bodies, which is why search is only the
     * fallback). The three rows are arranged to exercise the matcher: the first is the right
     * recording one second off, the second carries a junk duration the way the live index
     * really does, the third is a different cut two and a half minutes longer.
     */
    val lrclibSearch = """
        [
          {
            "id": 37013869,
            "name": "22",
            "trackName": "22",
            "artistName": "Taylor Swift",
            "albumName": "Red",
            "duration": 231.0,
            "instrumental": false,
            "hasWordSync": false,
            "plainLyrics": "It feels like a perfect night\nTo dress up like hipsters",
            "syncedLyrics": "[00:04.62] It feels like a perfect night\n[00:07.10] To dress up like hipsters",
            "lyricsfile": "version: '1.0'\nmetadata:\n  title: '22'"
          },
          {
            "id": 34508701,
            "name": "22",
            "trackName": "22",
            "artistName": "Taylor Swift",
            "albumName": "Red",
            "duration": 4.0,
            "instrumental": false,
            "hasWordSync": false,
            "plainLyrics": "It feels like a perfect night",
            "syncedLyrics": "[00:04.62] It feels like a perfect night",
            "lyricsfile": "version: '1.0'\nmetadata:\n  title: '22'"
          },
          {
            "id": 35265397,
            "name": "22",
            "trackName": "22",
            "artistName": "Taylor Swift",
            "albumName": "The Red Tour",
            "duration": 486.0,
            "instrumental": false,
            "hasWordSync": false,
            "plainLyrics": "It feels like a perfect night",
            "syncedLyrics": "[00:04.62] It feels like a perfect night",
            "lyricsfile": "version: '1.0'\nmetadata:\n  title: '22'"
          }
        ]
    """.trimIndent()

    /* ── SimpMusic ──────────────────────────────────────────────────────────── */

    /**
     * `GET /v1/{videoId}`. Note what the wrapper does (`data` is an **array** even for a
     * direct fetch), that the plain body is singular (`plainLyric`), and that
     * `richSyncLyrics` is present alongside line-level `syncedLyrics` — word-level timing
     * the app does not model. `trackType` is one of `SONG`/`VIDEO`.
     */
    val simpmusicGet = """
        {
          "type": "success",
          "data": [
            {
              "id": "698227d1002a86a64ca4",
              "videoId": "Y9SmNz2RofI",
              "songTitle": "This Is My Kingdom Come",
              "artistName": "Demons Running",
              "albumName": "Album",
              "durationSeconds": 210,
              "plainLyric": "When your days are cold, and the cards all fold\nAnd the saints we see are all made of gold",
              "syncedLyrics": "[00:10.09] When your days are cold, and the cards all fold\n[00:16.05] And the saints we see are all made of gold",
              "richSyncLyrics": "[00:10.95] <00:10.95>When<00:11.26> <00:11.29>your<00:11.38> <00:11.39>days<00:11.48> <00:11.49>are<00:11.54> <00:11.58>cold,<00:11.69>",
              "trackType": "SONG",
              "vote": 0
            }
          ],
          "success": true
        }
    """.trimIndent()

    /** A hit whose lyrics are all blank — the not-found hiding behind a 200. */
    val simpmusicGetEmpty = """
        {
          "type": "success",
          "data": [
            {
              "id": "abc123",
              "videoId": "Y9SmNz2RofI",
              "songTitle": "This Is My Kingdom Come",
              "artistName": "Demons Running",
              "durationSeconds": 210,
              "trackType": "VIDEO",
              "vote": 0
            }
          ],
          "success": true
        }
    """.trimIndent()

    /**
     * `GET /v1/search` — rows carry **no lyric bodies at all**, which is why this provider is
     * two hops for a local song: the search picks the video, the fetch gets the words.
     * Durations are arranged around a 210-second query so the ±2 s window has both a near
     * miss (210) and a wrong recording (163) to separate.
     */
    val simpmusicSearch = """
        {
          "type": "success",
          "data": [
            {
              "id": "6ac6ca9500194552fd72",
              "videoId": "Y9SmNz2RofI",
              "songTitle": "Demons",
              "artistName": "Imagine Dragons",
              "durationSeconds": 210
            },
            {
              "id": "6ac662be003a1a857615",
              "videoId": "2ZgaxSABdOg",
              "songTitle": "Démons",
              "artistName": "Dala",
              "durationSeconds": 163
            }
          ],
          "success": true
        }
    """.trimIndent()

    val simpmusicSearchEmpty = """
        {
          "type": "success",
          "data": [],
          "success": true
        }
    """.trimIndent()

    val simpmusicNotFound =
        """{"type":"error","error":{"error":true,"code":404,"reason":"Lyrics not found for videoId: zzzzzzzzzzzz"},"success":false}"""

    val simpmusicTooManyRequests =
        """{"success": false, "error": {"error": true, "code": 429, "reason": "Too many requests, please try again later"}}"""

    /**
     * What the gate answers when the User-Agent is not the one the official client sends.
     * Every probe without `SimpMusicLyrics/1.0` got this, browser UA included.
     */
    val simpmusicForbidden =
        """{"success": false, "error": {"error": true, "code": 403, "reason": "This API is only available to SimpMusic clients"}}"""

    /**
     * A client with the same JSON configuration as [com.hamgar.soundvibe.core.network.soundvibeHttpClient],
     * over a [MockEngine] that hands [handler] every request. The shared client cannot be
     * reused in tests: it resolves its engine from the platform classpath, and the assertions
     * here need to see the outgoing request.
     */
    fun client(handler: MockRequestHandler): HttpClient = HttpClient(MockEngine(handler)) {
        install(ContentNegotiation) {
            json(
                Json {
                    ignoreUnknownKeys = true
                    explicitNulls = false
                },
            )
        }
    }
}
