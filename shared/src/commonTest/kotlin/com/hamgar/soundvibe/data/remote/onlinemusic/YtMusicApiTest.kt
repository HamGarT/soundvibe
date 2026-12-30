package com.hamgar.soundvibe.data.remote.onlinemusic

import com.hamgar.soundvibe.domain.model.AudioFormat
import com.hamgar.soundvibe.domain.model.OnlineSearchRowType
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.http.content.TextContent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class YtMusicApiTest {
    @Test
    fun `guest recommendations keep home picks and fill missing types from explore`() = runTest {
        val home = """
            {"musicCarouselShelfRenderer":{"contents":[
              {"musicResponsiveListItemRenderer":{
                "playlistItemData":{"videoId":"song-id"},
                "flexColumns":[
                  {"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"First song"}]}}},
                  {"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"First artist"},{"text":" • "},{"text":"10K plays"}]}}}
                ]}},
              {"musicTwoRowItemRenderer":{
                "title":{"runs":[{"text":"First playlist"}]},
                "navigationEndpoint":{"browseEndpoint":{"browseId":"VLPL-first"}}}},
              {"musicTwoRowItemRenderer":{
                "title":{"runs":[{"text":"Duplicate song"}]},
                "navigationEndpoint":{"watchEndpoint":{"videoId":"song-id"}}}},
              {"musicTwoRowItemRenderer":{
                "title":{"runs":[{"text":"An artist"}]},
                "navigationEndpoint":{"browseEndpoint":{"browseId":"UC-artist"}}}}
            ]}}
        """.trimIndent()
        val explore = """
            {"gridRenderer":{"items":[
              {"musicTwoRowItemRenderer":{
                "title":{"runs":[{"text":"First album"}]},
                "navigationEndpoint":{"browseEndpoint":{"browseId":"MPREb_album"}}}},
              {"musicTwoRowItemRenderer":{
                "title":{"runs":[{"text":"Extra playlist"}]},
                "navigationEndpoint":{"browseEndpoint":{"browseId":"VLPL-extra"}}}}
            ]}}
        """.trimIndent()
        val requests = mutableListOf<String>()
        val client = HttpClient(MockEngine { request ->
            val body = (request.body as TextContent).text
            requests += body
            respond(if ("FEmusic_home" in body) home else explore)
        })

        try {
            val rows = YtMusicApi(client).browseRecommendations()
            assertEquals(2, requests.size)
            assertTrue("FEmusic_home" in requests[0])
            assertTrue("FEmusic_explore" in requests[1])
            assertEquals(listOf(OnlineSearchRowType.SONG, OnlineSearchRowType.PLAYLIST, OnlineSearchRowType.ALBUM), rows.map { it.type })
            assertEquals(listOf("First song", "First playlist", "First album"), rows.map { it.title })
            assertEquals("First artist • 10K plays", rows[0].subtitle)
            assertEquals("First artist", rows[0].artist)
            assertEquals("PL-first", rows[1].collectionId)
            assertEquals("MPREb_album", rows[2].collectionId)
        } finally {
            client.close()
        }
    }


    @Test
    fun `radio parses playable tracks across artists`() {
        val response = """
            {"contents":{"singleColumnMusicWatchNextResultsRenderer":{"tabbedRenderer":
            {"watchNextTabbedResultsRenderer":{"tabs":[{"tabRenderer":{"content":
            {"musicQueueRenderer":{"content":{"playlistPanelRenderer":{"contents":[
            {"playlistPanelVideoRenderer":{"videoId":"seed","title":{"runs":[{"text":"Seed"}]},
              "longBylineText":{"runs":[{"text":"Artist A","navigationEndpoint":{"browseEndpoint":{"browseId":"UCa"}}}]}}},
            {"playlistPanelVideoWrapperRenderer":{"primaryRenderer":{"playlistPanelVideoRenderer":
              {"videoId":"next","title":{"runs":[{"text":"Next Song"}]},
               "longBylineText":{"runs":[{"text":"Artist B","navigationEndpoint":{"browseEndpoint":{"browseId":"UCb"}}}]}}}}},
            {"playlistPanelVideoRenderer":{"videoId":"blocked","unplayableText":{},"title":{"runs":[{"text":"Blocked"}]}}}
            ]}}}}}}]}}}}}
        """.trimIndent()

        val tracks = parseRadioResponse(response)

        assertEquals(listOf("seed", "next"), tracks.map(YtMusicApi.Track::videoId))
        assertEquals("Artist B", tracks[1].artist)
    }

    // ---- search parsing ----

    @Test
    fun `search parses rows with their type, subtitle and thumbnail`() = runTest {
        val rows = parseSearchResponse(YtMusicFixtures.searchResponse)

        // Five rows survive: the card's artist, song, video, album, playlist. The top-result
        // card's inner preview is not a row, the podcast has nothing to open, and the repeat
        // dedupes.
        assertEquals(5, rows.size)
        assertEquals(
            YtMusicApi.Track(
                videoId = "dQw4w9WgXcQ",
                title = "Get Lucky (feat. Pharrell Williams)",
                artist = "Daft Punk, Pharrell Williams",
                type = OnlineSearchRowType.SONG,
                subtitle = "Song · Daft Punk, Pharrell Williams",
                // The largest of the two thumbnails, not the first.
                thumbUrl = "https://yt3.googleusercontent.com/song120.jpg",
            ),
            rows[1],
        )
    }

    @Test
    fun `search falls back to plain text when a row has no linked artists`() = runTest {
        val rows = parseSearchResponse(YtMusicFixtures.searchResponse)

        // No UC… links in this row: the type label and separator are stripped from the raw
        // runs, which is what leaves the channel name.
        val video = rows[2]
        assertEquals("Some Video", video.title)
        assertEquals("Some Channel", video.artist)
        assertEquals(OnlineSearchRowType.VIDEO, video.type)
        assertEquals("Video · Some Channel", video.subtitle)
        assertTrue(video.thumbUrl.orEmpty().startsWith("https://i.ytimg.com/"))
    }

    @Test
    fun `search reads the artist from a top-result card`() = runTest {
        val rows = parseSearchResponse(YtMusicFixtures.searchResponse)

        val artist = rows[0]
        assertEquals(OnlineSearchRowType.ARTIST, artist.type)
        assertEquals("Daft Punk", artist.title)
        assertEquals("UCRr1xG_2WIDs18a6cIiCxeA", artist.artistBrowseId)
        assertNull(artist.videoId)
        assertNull(artist.collectionId)
        // The card's own lines, and its circular avatar.
        assertEquals("Artist · 236M monthly audience", artist.subtitle)
        assertTrue(artist.thumbUrl.orEmpty().startsWith("https://lh3.googleusercontent.com/"))
    }

    @Test
    fun `search reads albums and playlists as collections`() = runTest {
        val rows = parseSearchResponse(YtMusicFixtures.searchResponse)

        val album = rows[3]
        assertEquals(OnlineSearchRowType.ALBUM, album.type)
        assertEquals("Random Access Memories", album.title)
        assertEquals("OLAK5uy_testAlbumId", album.collectionId)
        assertNull(album.videoId)
        // The largest cover the row offered — 544px, not the 60px preview.
        assertEquals("https://yt3.googleusercontent.com/album544.jpg", album.thumbUrl)

        val playlist = rows[4]
        assertEquals(OnlineSearchRowType.PLAYLIST, playlist.type)
        assertEquals("PLtestPlaylistId", playlist.collectionId)
        assertNull(playlist.videoId)
    }

    @Test
    fun `search drops rows nothing can open`() = runTest {
        val rows = parseSearchResponse(YtMusicFixtures.searchResponse)

        // The podcast row has no video, no collection and no artist link — showing it would
        // be showing a tap that goes nowhere.
        assertTrue(rows.none { it.title == "Some Podcast" })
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

    // ---- browse parsing ----

    @Test
    fun `browse reads a collection's shelf as tracks in order`() = runTest {
        val tracks = parseBrowseTracks(YtMusicFixtures.browsePlaylistResponse)

        // The third row has no video id and no ATV to fall back on, so it drops.
        assertEquals(2, tracks.size)
        assertEquals("zKSsP2084nU", tracks[0].videoId)
        assertEquals("Give Life Back to Music", tracks[0].title)
        assertEquals("Daft Punk", tracks[0].artist)
        assertEquals(OnlineSearchRowType.SONG, tracks[0].type)
        // The album column, found by the link it carries rather than its position.
        assertEquals("Random Access Memories", tracks[0].album)
        assertEquals("iNjGNNoUjkk", tracks[1].videoId)
        assertEquals("Random Access Memories", tracks[1].album)
    }

    @Test
    fun `browse reads an artist page's song shelf the same way`() = runTest {
        val tracks = parseBrowseTracks(YtMusicFixtures.browseArtistResponse)

        assertEquals(2, tracks.size)
        assertEquals(listOf("J7p4bzqLvCw", "3_g2un5M350"), tracks.map { it.videoId })
        // No label on shelf rows: the play button's ATV is what says "catalog audio".
        assertEquals(OnlineSearchRowType.SONG, tracks[0].type)
        assertEquals("The Weeknd", tracks[0].artist)
        // Here the album sits two columns further along than on an album page — the link
        // is what the parse follows, so the shift does not matter.
        assertEquals("After Hours", tracks[0].album)
        // And a row with no album column stays blank rather than borrowing one from above.
        assertEquals("", tracks[1].album)
    }

    @Test
    fun `browse reads the artist's show-all playlist from the top songs shelf`() = runTest {
        val page = parseArtistPage(YtMusicFixtures.browseArtistResponse)

        // The same two songs, and the shelf's "Show all" id with the VL browse prefix off.
        assertEquals(listOf("J7p4bzqLvCw", "3_g2un5M350"), page.topSongs.map { it.videoId })
        assertEquals("OLAK5uy_testAllSongs", page.allSongsPlaylistId)
    }

    @Test
    fun `browse reads the shelves around an artist's songs`() = runTest {
        val page = parseArtistPage(YtMusicFixtures.browseArtistResponse)

        // Albums and singles arrive as collections: the album carries the play button's audio
        // playlist, the single names none and falls back to its own album-page id.
        assertEquals(listOf("OLAK5uy_afterHours"), page.albums.map { it.collectionId })
        assertEquals("After Hours", page.albums.first().title)
        assertEquals("2020", page.albums.first().subtitle)
        assertEquals(OnlineSearchRowType.ALBUM, page.albums.first().type)
        // The list thumb is re-asked at the size a card draws it.
        assertEquals("https://yt3.googleusercontent.com/AfterHours=w544-h544", page.albums.first().thumbUrl)

        assertEquals(listOf("MPREb_blindingLights"), page.singles.map { it.collectionId })
        assertEquals(OnlineSearchRowType.SINGLE, page.singles.first().type)

        // Videos are playable rows; the channel is the part of the byline before the separator.
        assertEquals(listOf("4NRXx6U8ABQ"), page.videos.map { it.videoId })
        assertEquals("The Weeknd", page.videos.first().artist)
        assertEquals(OnlineSearchRowType.VIDEO, page.videos.first().type)

        // Related artists name their channel, and nothing without one survives.
        assertEquals(listOf("UCRr1xG_2WIDs18a6cIiCxeA"), page.relatedArtists.map { it.artistBrowseId })
        assertEquals("Daft Punk", page.relatedArtists.first().title)
        assertEquals("8.3M subscribers", page.relatedArtists.first().subtitle)

        // The "See all" doors carry the shelf header's own browse id and params.
        assertEquals("UCG6aD1Xj1h7R793sVbGPfMg", page.albumSeeAll?.browseId)
        assertEquals("albumsParams", page.albumSeeAll?.params)
        assertEquals("Albums", page.albumSeeAll?.title)
        assertEquals("singlesParams", page.singleSeeAll?.params)
    }

    @Test
    fun `artist section grid reads the releases behind see-all`() = runTest {
        val releases = parseArtistSectionReleases(YtMusicFixtures.artistAlbumsSectionResponse)

        // The play button's audio playlist wins; a card without one falls back to its album id.
        assertEquals(listOf("OLAK5uy_afterHours", "MPREb_starboy"), releases.map { it.collectionId })
        assertEquals("After Hours", releases[0].title)
        assertEquals("2020", releases[0].subtitle)
    }

    @Test
    fun `search re-asks thumbnails at full size up front`() = runTest {
        val rows = parseSearchResponse(YtMusicFixtures.searchSizedThumbsResponse)

        // Rows arrived sized for their list slots; the cover and avatar tokens are bumped to
        // 544 square at parse time, so a page that draws the art near full-width gets real
        // pixels rather than an upscale of the list's 120.
        assertEquals("https://yt3.googleusercontent.com/GetLucky=w544-h544-l90-rj", rows[0].thumbUrl)
        assertEquals("https://yt3.googleusercontent.com/DaftPunk=s544-c-k-c0x00ffffff-no-rj", rows[1].thumbUrl)
        // A cover that already asked for the target size is left alone, not downscaled.
        assertEquals("https://yt3.googleusercontent.com/RAM=w544-h544-l90-rj", rows[2].thumbUrl)
    }

    @Test
    fun `browse leaves the show-all id null when the shelf has no button`() = runTest {
        // A collection page's shelf carries no "Show all": nothing to offer as more.
        val page = parseArtistPage(YtMusicFixtures.browsePlaylistResponse)

        assertEquals(listOf("zKSsP2084nU", "iNjGNNoUjkk"), page.topSongs.map { it.videoId })
        assertNull(page.allSongsPlaylistId)
    }

    @Test
    fun `browse rejects a response with no shelf`() = runTest {
        assertFailsWith<YtMusicException> {
            parseBrowseTracks("""{"contents": {}}""")
        }
    }

    // ---- player parsing ----

    @Test
    fun `player picks the muxed mp4 url first`() = runTest {
        val stream = parsePlayerResponse(YtMusicFixtures.playerResponse)

        assertEquals("https://example.com/muxed18", stream.url)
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
    fun `player offers the muxed url and then the adaptive fallback`() = runTest {
        val candidates = parsePlayerCandidates(YtMusicFixtures.playerResponse)

        assertEquals(
            listOf("https://example.com/muxed18", "https://example.com/audio140"),
            candidates.map { it.url },
        )
        assertEquals(AudioFormat.M4A, candidates[1].format)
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

        val rows = api.search("daft punk")

        assertEquals(5, rows.size)
        val request = assertNotNull(captured)
        assertEquals("music.youtube.com", request.url.host)
        assertEquals("Mozilla/5.0", request.headers[HttpHeaders.UserAgent])
        val body = assertNotNull(request.body as? TextContent).text
        assertTrue("\"clientName\":\"WEB_REMIX\"" in body)
        assertTrue("\"query\":\"daft punk\"" in body)
    }

    @Test
    fun `browse asks music youtube com with the vl prefix on the browse id`() = runTest {
        var captured: HttpRequestData? = null
        val api = YtMusicApi(HttpClient(MockEngine { request ->
            captured = request
            respond(YtMusicFixtures.browsePlaylistResponse, HttpStatusCode.OK, jsonHeaders)
        }))

        val tracks = api.browseCollectionTracks("OLAK5uy_testAlbumId")

        assertEquals(2, tracks.size)
        val request = assertNotNull(captured)
        assertEquals("music.youtube.com", request.url.host)
        assertTrue(request.url.encodedPath.contains("browse"))
        assertEquals("Mozilla/5.0", request.headers[HttpHeaders.UserAgent])
        val body = assertNotNull(request.body as? TextContent).text
        assertTrue("\"clientName\":\"WEB_REMIX\"" in body)
        assertTrue("\"browseId\":\"VLOLAK5uy_testAlbumId\"" in body)
    }

    @Test
    fun `browse asks an album page directly without the vl prefix`() = runTest {
        var captured: HttpRequestData? = null
        val api = YtMusicApi(HttpClient(MockEngine { request ->
            captured = request
            respond(YtMusicFixtures.browsePlaylistResponse, HttpStatusCode.OK, jsonHeaders)
        }))

        // A card that named no audio playlist falls back to the album's own page id, which the
        // `VL` prefix would break — so it is browsed directly.
        api.browseCollectionTracks("MPREb_testAlbum")

        val body = assertNotNull(captured?.body as? TextContent).text
        assertTrue("\"browseId\":\"MPREb_testAlbum\"" in body)
    }

    @Test
    fun `artist section asks with the shelf's params`() = runTest {
        var captured: HttpRequestData? = null
        val api = YtMusicApi(HttpClient(MockEngine { request ->
            captured = request
            respond(YtMusicFixtures.artistAlbumsSectionResponse, HttpStatusCode.OK, jsonHeaders)
        }))

        val releases = api.browseArtistSection("UCG6aD1Xj1h7R793sVbGPfMg", "albumsParams")

        assertEquals(2, releases.size)
        val body = assertNotNull(captured?.body as? TextContent).text
        assertTrue("\"browseId\":\"UCG6aD1Xj1h7R793sVbGPfMg\"" in body)
        assertTrue("\"params\":\"albumsParams\"" in body)
    }

    @Test
    fun `browse surfaces a non-200 as an error rather than an empty shelf`() = runTest {
        val api = YtMusicApi(HttpClient(MockEngine {
            respond("nope", HttpStatusCode.BadRequest, jsonHeaders)
        }))

        assertFailsWith<YtMusicException> { api.browseArtist("UCsomebody") }
    }

    // ---- verifying the stream before handing it over ----

    @Test
    fun `refresh never selects the URL the player already refused`() = runTest {
        val probed = mutableListOf<String>()
        val api = YtMusicApi(HttpClient(MockEngine { request ->
            if (request.url.host == "www.youtube.com") {
                respond(YtMusicFixtures.playerResponse, HttpStatusCode.OK, jsonHeaders)
            } else {
                probed.add(request.url.toString())
                respond("", HttpStatusCode.PartialContent, jsonHeaders)
            }
        }))

        val rejected = "https://example.com/muxed18"
        val stream = api.player("test-video", rejectedUrl = rejected)

        assertEquals("https://example.com/audio140", stream.url)
        assertFalse(rejected in probed)
    }

    @Test
    fun `player keeps the muxed url when it answers the probe`() = runTest {
        val api = YtMusicApi(YtMusicFixtures.client())

        val stream = api.player("dQw4w9WgXcQ")

        assertEquals("https://example.com/muxed18", stream.url)
    }

    @Test
    fun `player tries ios client when android urls are refused`() = runTest {
        val probed = mutableListOf<String>()
        val api = YtMusicApi(HttpClient(MockEngine { request ->
            if (request.url.host == "www.youtube.com") {
                val body = (request.body as? TextContent)?.text.orEmpty()
                val client = if ("\"clientName\":\"IOS\"" in body) "ios" else "android"
                val payload = YtMusicFixtures.playerResponse
                    .replace("https://example.com/audio140", "https://example.com/${client}140")
                    .replace("https://example.com/muxed18", "https://example.com/${client}18")
                respond(payload, HttpStatusCode.OK, jsonHeaders)
            } else {
                probed.add(request.url.toString())
                val ok = request.url.toString().contains("ios18")
                respond("", if (ok) HttpStatusCode.PartialContent else HttpStatusCode.Forbidden, jsonHeaders)
            }
        }))

        val stream = api.player("dQw4w9WgXcQ")

        assertEquals("https://example.com/ios18", stream.url)
        assertTrue(probed.any { it.contains("android18") })
        assertTrue(probed.any { it.contains("ios18") })
    }

    @Test
    fun `player falls back to muxed when probes are inconclusive`() = runTest {
        val api = YtMusicApi(YtMusicFixtures.client(reachable = { throw IllegalStateException("probe unavailable") }))

        val stream = api.player("dQw4w9WgXcQ")

        assertEquals("https://example.com/muxed18", stream.url)
    }

    @Test
    fun `player rejects URLs when every probe returns forbidden`() = runTest {
        val api = YtMusicApi(YtMusicFixtures.client(reachable = { false }))
        assertFailsWith<YtMusicException> { api.player("test-video") }
    }

    @Test
    fun `the probe asks for the first byte the player will ask for`() = runTest {
        var probe: HttpRequestData? = null
        val api = YtMusicApi(HttpClient(MockEngine { request ->
            if (request.url.host == "www.youtube.com") {
                respond(YtMusicFixtures.playerResponse, HttpStatusCode.OK, jsonHeaders)
            } else {
                probe = request
                respond("", HttpStatusCode.PartialContent, jsonHeaders)
            }
        }))

        val stream = api.player("dQw4w9WgXcQ")

        assertEquals("https://example.com/muxed18", stream.url)
        val request = assertNotNull(probe)
        assertEquals(HttpMethod.Get, request.method)
        assertEquals("bytes=0-0", request.headers[HttpHeaders.Range])
    }

    @Test
    fun `player asks youtube com as the android client`() = runTest {
        var captured: HttpRequestData? = null
        val api = YtMusicApi(HttpClient(MockEngine { request ->
            // The probes leave this host too, so only the player call itself is pinned here.
            if (request.url.host == "www.youtube.com") captured = request
            respond(YtMusicFixtures.playerResponse, HttpStatusCode.OK, jsonHeaders)
        }))

        val stream = api.player("dQw4w9WgXcQ")

        assertEquals("https://example.com/muxed18", stream.url)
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
