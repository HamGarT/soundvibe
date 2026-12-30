package com.hamgar.soundvibe.data.remote.onlinemusic

import com.hamgar.soundvibe.domain.model.AudioFormat
import com.hamgar.soundvibe.domain.model.OnlineSearchRowType
import io.ktor.client.HttpClient
import io.ktor.client.plugins.timeout
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

/** Stream URLs returned by the Android InnerTube player are bound to this client identity. */
internal const val YOUTUBE_ANDROID_USER_AGENT =
    "com.google.android.youtube/20.10.38 (Linux; U; Android 14) gzip"


/**
 * YouTube Music's private InnerTube API: search, the collections behind its rows, and the
 * stream behind one of its videos.
 *
 * Written against the wire format rather than a library, because every Android client for
 * this service pins it down to a conversation between three endpoints — and because the app
 * only needs those three. A third-party library would be another dependency, another set of
 * version bumps when YouTube changes a field name, and (for the popular ones) a licence the
 * app does not want on its classpath.
 *
 * Two contexts, on purpose. Search and browse run as `WEB_REMIX` — the YouTube Music web app
 * — because that flavour answers with the music-shaped result list (title, artist, plays)
 * instead of the general YouTube one. The player runs as `ANDROID`, because that is the
 * client whose responses carry a plain, unciphered stream URL: the web client would hand
 * back a `signatureCipher` that can only be opened by running YouTube's obfuscated player
 * JS, which this app has no interpreter for. The Android client is also honest about what
 * this is — the user agent below is the real one, and a browser UA would be turned away.
 *
 * All three shapes are frozen fixtures in the tests: [parseSearchResponse],
 * [parseBrowseTracks] and [parsePlayerCandidates] are where the format knowledge lives, and
 * they do not care which client asked.
 */
class YtMusicApi(private val client: HttpClient) {

    /** One row of results — search's or a collection page's — with everything the screen
     *  shows on it. A row is playable as it stands only when [videoId] is set; collection
     *  rows point at [collectionId] and artist rows at [artistBrowseId] instead. */
    data class Track(
        val videoId: String?,
        val title: String,
        /** The people, from the linked runs of the second column: artists or channels. */
        val artist: String,
        /** What the row points at — parsed from the response's type label, never matched
         *  as text downstream. */
        val type: OnlineSearchRowType,
        /** The second line as the row shows it: "Song · Daft Punk". */
        val subtitle: String,
        /** The response's own thumbnail for this row — square cover art or a cropped video
         *  still — or null when it carried none. */
        val thumbUrl: String?,
        /** The release this track sits on, read from the column linked to an album page
         *  (`MPREb…` is YouTube Music's id for one). Blank when the response does not show
         *  it, which is every search result: those carry the album's id in a menu item
         *  somewhere but never its name. */
        val album: String = "",
        /** The playlist id of an album, single or playlist row (`OLAK5uy…`, `PL…`). */
        val collectionId: String? = null,
        /** The channel id of an artist row (`UC…`). */
        val artistBrowseId: String? = null,
    )

    /**
     * A playable stream and the facts search could not know.
     *
     * [url] is live twice over: it points at a googlevideo host with an `expire` parameter a
     * few hours out, so it is fetched for one play and never stored — see
     * [com.hamgar.soundvibe.domain.repository.OnlineMusicRepository.resolveStream] — and it
     * has just answered a request for its first byte, because YouTube hands out plenty of
     * URLs that never do.
     */
    data class Stream(
        val url: String,
        val durationMs: Long,
        val format: AudioFormat,
        val userAgent: String = YOUTUBE_ANDROID_USER_AGENT,
    )

    /**
     * Search YouTube Music for [query].
     *
     * @throws YtMusicException when the request fails or the response is not the shape this
     * client knows — as opposed to simply finding nothing, which is an empty list.
     */
    suspend fun search(query: String): List<Track> {
        val response = client.post(SEARCH_URL) {
            contentType(ContentType.Application.Json)
            header("User-Agent", WEB_USER_AGENT)
            setBody(searchRequest(query))
        }
        if (response.status.value !in 200..299) {
            throw YtMusicException("Search failed: HTTP ${response.status.value}")
        }
        return parseSearchResponse(response.bodyAsText())
    }

    suspend fun radio(videoId: String): List<Track> {
        val response = client.post(NEXT_URL) {
            contentType(ContentType.Application.Json)
            header("User-Agent", WEB_USER_AGENT)
            setBody(buildJsonObject {
                putJsonObject("context") {
                    putJsonObject("client") {
                        put("clientName", WEB_REMIX_CLIENT_NAME)
                        put("clientVersion", WEB_REMIX_VERSION)
                        put("hl", "en")
                        put("gl", "US")
                    }
                }
                put("videoId", videoId)
                put("playlistId", "RDAMVM$videoId")
                put("params", "wAEB")
                put("enablePersistentPlaylistPanel", true)
                put("isAudioOnly", true)
                put("tunerSettingValue", "AUTOMIX_SETTING_NORMAL")
            }.toString())
        }
        if (response.status.value !in 200..299) {
            throw YtMusicException("Radio failed: HTTP ${response.status.value}")
        }
        return parseRadioResponse(response.bodyAsText())
    }

    /**
     * The tracks of a playlist, in order — which is also how an album plays.
     *
     * An album or single on YouTube Music *is* a playlist: its auto-playlist id (`OLAK5uy…`)
     * is what a collection row carries, and this is the round trip that turns the row's name
     * and cover into a queue. User playlists (`PL…`) answer the same way.
     *
     * [collectionId] is the collection's own id. The `VL` prefix is how YouTube Music asks
     * for a playlist rendered as a page, but an album page's own id (`MPREb…`, the fallback
     * when a card named no audio playlist) is browsed directly — asking for `VLMPREb…` would
     * not resolve.
     *
     * @throws YtMusicException when the request fails or the response carries no track shelf.
     */
    suspend fun browseCollectionTracks(collectionId: String): List<Track> =
        browse(if (collectionId.startsWith(ALBUM_ID_PREFIX)) collectionId else "VL$collectionId")

    /**
     * The songs an artist's page leads with, and every shelf around them.
     *
     * The shelf YouTube Music shows first is the handful enough for a tap on an artist row to
     * start hearing them; the shelves around it are the albums, singles, videos and related
     * artists the page draws below. The songs shelf's own "Show all" is the door to the whole
     * song list — the channel's auto-playlist (`OLAK5uy_…`) — which [ArtistPage.allSongsPlaylistId]
     * names so the artist page can offer it as "more".
     *
     * @param browseId the artist's channel id (`UC…`).
     * @throws YtMusicException when the request fails or the response carries no artist content.
     */
    suspend fun browseArtist(browseId: String): ArtistPage {
        val response = client.post(BROWSE_URL) {
            contentType(ContentType.Application.Json)
            header("User-Agent", WEB_USER_AGENT)
            setBody(browseRequest(browseId))
        }
        if (response.status.value !in 200..299) {
            throw YtMusicException("Browse failed: HTTP ${response.status.value}")
        }
        return parseArtistPage(response.bodyAsText())
    }

    /**
     * One artist shelf's full list, fetched by the browse id and opaque `params` the shelf's
     * header carries — the round trip a shelf's "See all" makes, for albums and singles alike.
     *
     * @throws YtMusicException when the request fails or the response carries no release grid.
     */
    suspend fun browseArtistSection(browseId: String, params: String?): List<Track> {
        val response = client.post(BROWSE_URL) {
            contentType(ContentType.Application.Json)
            header("User-Agent", WEB_USER_AGENT)
            setBody(browseRequest(browseId, params))
        }
        if (response.status.value !in 200..299) {
            throw YtMusicException("Browse failed: HTTP ${response.status.value}")
        }
        return parseArtistSectionReleases(response.bodyAsText())
    }

    /**
     * One artist page's answer.
     *
     * [allSongsPlaylistId] is the channel's auto-playlist (`OLAK5uy_…`) the songs shelf's
     * "Show all" button points at — fetched exactly like any playlist, but only when the fuller
     * list is actually asked for, so a tap on an artist never pays for the whole catalog up
     * front. The shelves beside it carry the releases, videos and related artists, each with an
     * optional [ShelfDoor] when the header advertises a fuller list.
     */
    data class ArtistPage(
        val topSongs: List<Track>,
        val allSongsPlaylistId: String?,
        val albums: List<Track> = emptyList(),
        val singles: List<Track> = emptyList(),
        val videos: List<Track> = emptyList(),
        val relatedArtists: List<Track> = emptyList(),
        val albumSeeAll: ShelfDoor? = null,
        val singleSeeAll: ShelfDoor? = null,
    )

    /** The artist id, opaque `params` and title behind a shelf's "See all". */
    data class ShelfDoor(
        val browseId: String,
        val params: String?,
        val title: String,
    )

    /**
     * The artists on YouTube Music's worldwide charts, most popular first.
     *
     * The charts page (`FEmusic_charts`) is a stack of shelves — top songs, top artists, top
     * videos — and this reads the one whose header names artists, so a shift in whether songs
     * or artists lead the page cannot hand back the wrong list. Each row is the artist's
     * channel, its avatar and whatever line YouTube prints under the name; nothing here is a
     * track, so a tap belongs on the artist page exactly as a search artist row does.
     *
     * @throws YtMusicException when the request fails or the response carries no artists shelf.
     */
    suspend fun browseChartsArtists(): List<Track> {
        val response = client.post(BROWSE_URL) {
            contentType(ContentType.Application.Json)
            header("User-Agent", WEB_USER_AGENT)
            setBody(browseRequest(CHARTS_BROWSE_ID))
        }
        if (response.status.value !in 200..299) {
            throw YtMusicException("Charts failed: HTTP ${response.status.value}")
        }
        return parseChartsArtists(response.bodyAsText())
    }

    suspend fun browseChartsSongs(): List<Track> {
        val response = client.post(BROWSE_URL) {
            contentType(ContentType.Application.Json)
            header("User-Agent", WEB_USER_AGENT)
            setBody(browseRequest(CHARTS_BROWSE_ID))
        }
        if (response.status.value !in 200..299) {
            throw YtMusicException("Charts failed: HTTP ${response.status.value}")
        }
        return parseChartsSongs(response.bodyAsText())
    }

    suspend fun browseRecommendations(): List<Track> {
        val home = browseRecommendationPage(HOME_BROWSE_ID)
        val missingTypes = setOf(OnlineSearchRowType.SONG, OnlineSearchRowType.PLAYLIST, OnlineSearchRowType.ALBUM) -
            home.map(Track::type).toSet()
        if (missingTypes.isEmpty()) return home

        val explore = browseRecommendationPage(EXPLORE_BROWSE_ID)
        return (home + explore.filter { it.type in missingTypes }).distinctBy(Track::rowKey)
    }

    private suspend fun browseRecommendationPage(browseId: String): List<Track> = try {
        val response = client.post(BROWSE_URL) {
            contentType(ContentType.Application.Json)
            header("User-Agent", WEB_USER_AGENT)
            setBody(browseRequest(browseId))
        }
        if (response.status.value in 200..299) parseRecommendations(response.bodyAsText()) else emptyList()
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (_: Exception) {
        emptyList()
    }

    private suspend fun browse(browseId: String): List<Track> {
        val response = client.post(BROWSE_URL) {
            contentType(ContentType.Application.Json)
            header("User-Agent", WEB_USER_AGENT)
            setBody(browseRequest(browseId))
        }
        if (response.status.value !in 200..299) {
            throw YtMusicException("Browse failed: HTTP ${response.status.value}")
        }
        return parseBrowseTracks(response.bodyAsText())
    }

    /**
     * The live stream for one video id.
     *
     * The URLs in the response are not taken on faith. YouTube's adaptive (audio-only)
     * URLs are minted and then refused — every request to them answers 403, whatever the
     * user agent, address family or freshness of the link — while the muxed one (audio and
     * video together, lower bitrate) keeps working. So each candidate is asked for its
     * first byte with the very `Range: bytes=0-0` GET ExoPlayer will issue a moment later,
     * and the first one that answers 2xx wins. A refused adaptive URL costs one probe and
     * falls through to the muxed entry; if no probe can give a definitive answer, the first
     * candidate is returned so a probe-side network quirk does not block playback.
     *
     * @throws YtMusicException when the video cannot be played (region-blocked, removed,
     * age-restricted), or when every URL in the response is refused.
     */
    suspend fun player(videoId: String, rejectedUrl: String? = null): Stream {
        var unverified: Stream? = null
        val android = runCatching {
            playerWithClient(videoId, ANDROID_CLIENT_NAME, ANDROID_CLIENT_VERSION, ANDROID_USER_AGENT, androidSdkVersion = 34)
        }.getOrNull().orEmpty()
        pickReachable(android.filterNot { it.url == rejectedUrl }).also { result ->
            result.reachable?.let { return it }
            unverified = result.unverified ?: unverified
        }

        // Some videos return URLs that are refused for ANDROID but playable for IOS / WEB.
        val ios = runCatching {
            playerWithClient(videoId, IOS_CLIENT_NAME, IOS_CLIENT_VERSION, IOS_USER_AGENT, androidSdkVersion = null)
        }.getOrNull().orEmpty()
        pickReachable(ios.filterNot { it.url == rejectedUrl }).also { result ->
            result.reachable?.let { return it }
            unverified = result.unverified ?: unverified
        }

        val web = runCatching {
            playerWithClient(videoId, WEB_REMIX_CLIENT_NAME, WEB_REMIX_VERSION, WEB_USER_AGENT, androidSdkVersion = null)
        }.getOrNull().orEmpty()
        pickReachable(web.filterNot { it.url == rejectedUrl }).also { result ->
            result.reachable?.let { return it }
            unverified = result.unverified ?: unverified
        }

        return unverified
            ?: throw YtMusicException("No direct stream URL (ciphered or absent)")
    }

    private suspend fun playerWithClient(
        videoId: String,
        clientName: String,
        clientVersion: String,
        userAgent: String,
        androidSdkVersion: Int?,
    ): List<Stream> {
        val response = client.post(PLAYER_URL) {
            contentType(ContentType.Application.Json)
            header("User-Agent", userAgent)
            header("X-Goog-Api-Format-Version", "2")
            timeout {
                requestTimeoutMillis = 12_000
                connectTimeoutMillis = 8_000
                socketTimeoutMillis = 12_000
            }
            setBody(playerRequest(videoId, clientName, clientVersion, androidSdkVersion))
        }
        if (response.status.value !in 200..299) {
            throw YtMusicException("Player failed: HTTP ${response.status.value}")
        }
        return parsePlayerCandidates(response.bodyAsText()).map { it.copy(userAgent = userAgent) }
    }

    private data class ProbeChoice(val reachable: Stream? = null, val unverified: Stream? = null)

    private suspend fun pickReachable(candidates: List<Stream>): ProbeChoice {
        var firstUnknown: Stream? = null
        for (candidate in candidates) {
            when (probeUrl(candidate.url, candidate.userAgent)) {
                ProbeResult.REACHABLE -> return ProbeChoice(reachable = candidate)
                ProbeResult.UNKNOWN -> {
                    if (firstUnknown == null) firstUnknown = candidate
                }
                ProbeResult.REFUSED -> Unit
            }
        }
        return ProbeChoice(unverified = firstUnknown)
    }

    private enum class ProbeResult { REACHABLE, REFUSED, UNKNOWN }

    /**
     * Probes [url] for its first byte.
     *
     * A 2xx means reachable. A definitive non-2xx means refused by this probe. A probe-side
     * failure means unknown (not proof the player cannot open it).
     */
    private suspend fun probeUrl(url: String, userAgent: String): ProbeResult = runCatching {
        val probe = client.get(url) {
            header(HttpHeaders.Range, "bytes=0-0")
            header(HttpHeaders.UserAgent, userAgent)
            header("Referer", "https://www.youtube.com/")
        }
        val status = probe.status.value
        // Drains the one byte (or the empty error body) so the connection returns to the pool.
        runCatching { probe.bodyAsText() }
        if (status in 200..299) ProbeResult.REACHABLE else ProbeResult.REFUSED
    }.getOrDefault(ProbeResult.UNKNOWN)

    private fun searchRequest(query: String): String = buildJsonObject {
        putJsonObject("context") {
            putJsonObject("client") {
                put("clientName", "WEB_REMIX")
                put("clientVersion", WEB_REMIX_VERSION)
                // The response is labelled in English either way — no parsing depends on the
                // locale — but naming one keeps the reply from varying with the phone's.
                put("hl", "en")
                put("gl", "US")
            }
        }
        put("query", query)
    }.toString()

    private fun browseRequest(browseId: String, params: String? = null): String = buildJsonObject {
        putJsonObject("context") {
            putJsonObject("client") {
                put("clientName", "WEB_REMIX")
                put("clientVersion", WEB_REMIX_VERSION)
                put("hl", "en")
                put("gl", "US")
            }
        }
        put("browseId", browseId)
        // An artist shelf's "See all" asks for a section, not a page: the shelf header names
        // the params, and omitting them would return the artist page all over again.
        if (params != null) put("params", params)
    }.toString()

    private fun playerRequest(
        videoId: String,
        clientName: String,
        clientVersion: String,
        androidSdkVersion: Int?,
    ): String = buildJsonObject {
        putJsonObject("context") {
            putJsonObject("client") {
                put("clientName", clientName)
                put("clientVersion", clientVersion)
                if (androidSdkVersion != null) put("androidSdkVersion", androidSdkVersion)
                put("hl", "en")
                put("gl", "US")
            }
        }
        put("videoId", videoId)
        // Without both, YouTube answers with a login wall for a share of otherwise playable
        // videos. They tell the service the caller has already accepted whatever the content
        // is, which — for a client that only ever asks for audio — it has.
        put("contentCheckOk", true)
        put("racyCheckOk", true)
    }.toString()

    private companion object {
        const val SEARCH_URL = "https://music.youtube.com/youtubei/v1/search?prettyPrint=false"
        const val NEXT_URL = "https://music.youtube.com/youtubei/v1/next?prettyPrint=false"
        const val BROWSE_URL = "https://music.youtube.com/youtubei/v1/browse?prettyPrint=false"
        const val CHARTS_BROWSE_ID = "FEmusic_charts"
        const val HOME_BROWSE_ID = "FEmusic_home"
        const val EXPLORE_BROWSE_ID = "FEmusic_explore"
        const val ALBUM_ID_PREFIX = "MPREb_"
        const val PLAYER_URL = "https://www.youtube.com/youtubei/v1/player?prettyPrint=false"
        const val WEB_REMIX_CLIENT_NAME = "WEB_REMIX"
        const val WEB_REMIX_VERSION = "1.20250310.01.00"
        const val ANDROID_CLIENT_NAME = "ANDROID"
        const val ANDROID_CLIENT_VERSION = "20.10.38"
        const val WEB_USER_AGENT = "Mozilla/5.0"
        const val ANDROID_USER_AGENT = YOUTUBE_ANDROID_USER_AGENT
        const val IOS_CLIENT_NAME = "IOS"
        const val IOS_CLIENT_VERSION = "19.45.4"
        const val IOS_USER_AGENT =
            "com.google.ios.youtube/19.45.4 (iPhone16,2; U; CPU iOS 18_1_0 like Mac OS X;)"
    }
}

/** Raised when YouTube Music fails a request or changes the shape of an answer. */
class YtMusicException(message: String) : Exception(message)

/**
 * Pulls the rows out of a search response.
 *
 * The response is a tree of optional wrappers three deep before it reaches anything useful,
 * so every step here is a nullable lookup: a section that is a shelf rather than a list, a
 * row that is a top card rather than a row, a run with no link in it — each is skipped, not
 * fatal. What a row must have is one of the three things a tap can use: a video id, a
 * collection id, or — for an artist — the channel its own link points at. Rows with none of
 * those (profiles, podcasts the player will not open) are dropped rather than shown as
 * dead taps.
 *
 * The one exception is the top-result card above the list: when the query names an artist,
 * the card *is* that artist — its name, audience and avatar live on the card, and its tap
 * carries the channel. A card for any other top result (a song, an album) is skipped, but
 * an artist card becomes exactly the row the artist would otherwise be missed for.
 *
 * Internal rather than private purely so the fixtures in the tests can exercise it.
 */
internal fun parseRadioResponse(text: String): List<YtMusicApi.Track> {
    val root = parseJson(text) ?: throw YtMusicException("Radio response was not JSON")
    val items = root.objOrNull("contents")
        ?.objOrNull("singleColumnMusicWatchNextResultsRenderer")
        ?.objOrNull("tabbedRenderer")
        ?.objOrNull("watchNextTabbedResultsRenderer")
        ?.arrOrNull("tabs")
        ?.firstOrNull()
        ?.objOrNull("tabRenderer")
        ?.objOrNull("content")
        ?.objOrNull("musicQueueRenderer")
        ?.objOrNull("content")
        ?.objOrNull("playlistPanelRenderer")
        ?.arrOrNull("contents")
        ?: throw YtMusicException("Radio response had no queue")

    return items.mapNotNull { item ->
        val renderer = item.objOrNull("playlistPanelVideoRenderer")
            ?: item.objOrNull("playlistPanelVideoWrapperRenderer")
                ?.objOrNull("primaryRenderer")
                ?.objOrNull("playlistPanelVideoRenderer")
            ?: return@mapNotNull null
        if (renderer.objOrNull("unplayableText") != null) return@mapNotNull null
        val id = renderer.strOrNull("videoId") ?: return@mapNotNull null
        val title = renderer.objOrNull("title")?.arrOrNull("runs")
            ?.joinToString("") { it.strOrNull("text").orEmpty() }
            ?.takeIf(String::isNotBlank) ?: return@mapNotNull null
        val byline = renderer.objOrNull("longBylineText")?.arrOrNull("runs").orEmpty()
        val artists = byline.mapNotNull { run ->
            val browseId = run.objOrNull("navigationEndpoint")
                ?.objOrNull("browseEndpoint")?.strOrNull("browseId")
            run.strOrNull("text")?.takeIf { browseId?.startsWith("UC") == true }
        }
        val artist = artists.joinToString(", ").ifBlank {
            byline.firstOrNull()?.strOrNull("text").orEmpty()
        }
        YtMusicApi.Track(
            videoId = id,
            title = title,
            artist = artist,
            type = OnlineSearchRowType.SONG,
            subtitle = artist,
            thumbUrl = renderer.objOrNull("thumbnail")
                ?.arrOrNull("thumbnails")
                ?.lastOrNull()?.strOrNull("url"),
        )
    }.distinctBy(YtMusicApi.Track::videoId)
}

internal fun parseSearchResponse(text: String): List<YtMusicApi.Track> {
    val root = parseJson(text) ?: throw YtMusicException("Search response was not JSON")
    val sections = root
        .objOrNull("contents")
        ?.objOrNull("tabbedSearchResultsRenderer")
        ?.arrOrNull("tabs")
        ?.firstOrNull()
        ?.objOrNull("tabRenderer")
        ?.objOrNull("content")
        ?.objOrNull("sectionListRenderer")
        ?.arrOrNull("contents")
        ?: throw YtMusicException("Search response had no results section")

    val tracks = buildList {
        for (section in sections) {
            val card = section.objOrNull("musicCardShelfRenderer")
            if (card != null) {
                card.toCardArtistRow()?.let(::add)
                continue
            }
            val item = section
                .objOrNull("itemSectionRenderer")
                ?.arrOrNull("contents")
                ?.firstOrNull()
                ?.objOrNull("musicResponsiveListItemRenderer") ?: continue

            add(parseResponsiveRow(item) ?: continue)
        }
    }

    // The same track can appear as both the top card's list row and a normal row. LazyColumn
    // keys on the id, where a repeat is a crash rather than an inconvenience.
    return tracks.distinctBy(YtMusicApi.Track::rowKey)
}

/**
 * Pulls the tracks out of a browse response — an album/playlist page or an artist page.
 *
 * The two pages wrap their shelf differently (a playlist sits in the secondary column of a
 * two-column layout, an artist's songs in the single-column one), so rather than pinning two
 * walks this finds the first shelf in document order that actually carries items and reads
 * it: the top shelf is the songs on an artist page and the track list on a collection page,
 * which is exactly what the caller asked for. Rows come out through the same
 * [parseResponsiveRow] as search, because they are the same row shape — YouTube renders a
 * list item once.
 *
 * Internal rather than private purely so the fixtures in the tests can exercise it.
 */
internal fun parseBrowseTracks(text: String): List<YtMusicApi.Track> {
    val root = parseJson(text) ?: throw YtMusicException("Browse response was not JSON")
    val shelf = root.findShelf() ?: throw YtMusicException("Browse response had no track shelf")

    val tracks = shelf.arrOrNull("contents").orEmpty()
        .mapNotNull { item ->
            item.objOrNull("musicResponsiveListItemRenderer")?.let(::parseResponsiveRow)
        }
    return tracks.distinctBy(YtMusicApi.Track::rowKey)
}

/**
 * An artist page, parsed whole: the songs shelf plus the shelves around it.
 *
 * The songs shelf is the same one [parseBrowseTracks] reads; this additionally walks the
 * carousels YouTube draws below it and groups them by the English title of their header
 * (`hl=en` is pinned on the request): "Albums", "Singles & EPs", "Videos" and "Related".
 * Only those sections are read because only those are what the artist response publishes —
 * there is no "Appears On" or "Compilations" shelf to read.
 *
 * A body with neither a shelf nor a carousel is rejected; an artist who has no song shelf but
 * does have albums still parses, so the page can show what it has rather than nothing. The
 * "Show all" doors come from the header's own link, where [ShelfDoor.params] is what the
 * section request needs to return that shelf's fuller list.
 *
 * Internal rather than private purely so the fixtures in the tests can exercise it.
 */
internal fun parseArtistPage(text: String): YtMusicApi.ArtistPage {
    val root = parseJson(text) ?: throw YtMusicException("Browse response was not JSON")
    val shelf = root.findShelf()
    val carousels = root.findCarousels()
    if (shelf == null && carousels.isEmpty()) {
        throw YtMusicException("Browse response had no artist content")
    }

    val topSongs = shelf?.arrOrNull("contents").orEmpty()
        .mapNotNull { item ->
            item.objOrNull("musicResponsiveListItemRenderer")?.let(::parseResponsiveRow)
        }
    val allSongsPlaylistId = shelf
        ?.objOrNull("bottomEndpoint")
        ?.objOrNull("browseEndpoint")
        ?.strOrNull("browseId")
        ?.removePrefix("VL")
        ?.takeIf(String::isNotBlank)

    fun carousel(title: String): JsonObject? =
        carousels.firstOrNull { carouselTitle(it).equals(title, ignoreCase = true) }

    fun releases(title: String, type: OnlineSearchRowType): List<YtMusicApi.Track> =
        carousel(title)?.let(::carouselItems).orEmpty()
            .mapNotNull { it.toCollectionTrack(type) }

    return YtMusicApi.ArtistPage(
        topSongs = topSongs.distinctBy(YtMusicApi.Track::rowKey),
        allSongsPlaylistId = allSongsPlaylistId,
        albums = releases("Albums", OnlineSearchRowType.ALBUM)
            .distinctBy(YtMusicApi.Track::rowKey),
        singles = releases("Singles & EPs", OnlineSearchRowType.SINGLE)
            .distinctBy(YtMusicApi.Track::rowKey),
        videos = carousel("Videos")?.let(::carouselItems).orEmpty()
            .mapNotNull { it.toVideoTrack() }
            .distinctBy(YtMusicApi.Track::rowKey),
        relatedArtists = carousel("Related")?.let(::carouselItems).orEmpty()
            .mapNotNull { it.toArtistTrack() }
            .distinctBy(YtMusicApi.Track::rowKey),
        albumSeeAll = carousel("Albums")?.let(::carouselDoor),
        singleSeeAll = carousel("Singles & EPs")?.let(::carouselDoor),
    )
}

/**
 * The releases behind an artist shelf's "See all".
 *
 * The section response is a grid of the same two-row cards the shelf showed, so a row maps to
 * a collection exactly as it does on the page. A list the response renders as a carousel
 * instead of a grid (some regions) reads the same way, and the row shape is shared with the
 * search/list rows so an MRLIR grid parses too.
 *
 * Internal rather than private purely so the fixtures in the tests can exercise it.
 */
internal fun parseArtistSectionReleases(text: String): List<YtMusicApi.Track> {
    val root = parseJson(text) ?: throw YtMusicException("Browse response was not JSON")
    val items = root.findGridItems()
        ?: root.findCarousels().firstOrNull()?.let(::carouselItems).orEmpty()

    return items.mapNotNull { item ->
        item.objOrNull("musicTwoRowItemRenderer")?.toCollectionTrack(OnlineSearchRowType.ALBUM)
            ?: item.objOrNull("musicResponsiveListItemRenderer")?.let(::parseResponsiveRow)
    }.distinctBy(YtMusicApi.Track::rowKey)
}

/**
 * The first `gridRenderer`'s items in the tree, or null when the page is not laid out as a
 * grid.
 *
 * Depth-first in document order, so "first" means the topmost grid the page drew — which is
 * the one a section response opens with.
 */
private fun JsonElement.findGridItems(): List<JsonObject>? {
    when (this) {
        is JsonObject -> {
            val grid = get("gridRenderer") as? JsonObject
            val items = grid?.arrOrNull("items")
            if (items != null) return items.mapNotNull { it as? JsonObject }
            values.forEach { child -> child.findGridItems()?.let { return it } }
        }
        is JsonArray -> forEach { it.findGridItems()?.let { return it } }
        else -> Unit
    }
    return null
}

/** The title of a carousel's header, or "" when it draws none. */
private fun carouselTitle(carousel: JsonObject): String =
    carousel.objOrNull("header")
        ?.objOrNull("musicCarouselShelfBasicHeaderRenderer")
        ?.objOrNull("title")
        ?.arrOrNull("runs")
        ?.joinToString("") { it.strOrNull("text").orEmpty() }
        .orEmpty()

/** The two-row card items of a carousel, unwrapped. */
private fun carouselItems(carousel: JsonObject): List<JsonObject> =
    carousel.arrOrNull("contents").orEmpty()
        .mapNotNull { it.objOrNull("musicTwoRowItemRenderer") }

/** The "See all" door a carousel's header advertises, or null when it has none. */
private fun carouselDoor(carousel: JsonObject): YtMusicApi.ShelfDoor? {
    val run = carousel.objOrNull("header")
        ?.objOrNull("musicCarouselShelfBasicHeaderRenderer")
        ?.objOrNull("title")
        ?.arrOrNull("runs")
        ?.firstOrNull() ?: return null
    val endpoint = run.objOrNull("navigationEndpoint")?.objOrNull("browseEndpoint") ?: return null
    val browseId = endpoint.strOrNull("browseId")?.takeIf(String::isNotBlank) ?: return null
    return YtMusicApi.ShelfDoor(
        browseId = browseId,
        params = endpoint.strOrNull("params"),
        title = carouselTitle(carousel),
    )
}

/** One two-row card as a collection row, or null when it names no collection to open. */
private fun JsonObject.toCollectionTrack(type: OnlineSearchRowType): YtMusicApi.Track? {
    val title = twoRowTitle() ?: return null
    val collectionId = twoRowPlaylistId() ?: twoRowBrowseId() ?: return null
    return YtMusicApi.Track(
        videoId = null,
        title = title,
        artist = "",
        type = type,
        subtitle = twoRowSubtitle(),
        thumbUrl = twoRowThumbUrl(),
        album = "",
        collectionId = collectionId,
        artistBrowseId = null,
    )
}

/** Guest Home and Explore both mix clickable tracks and collection cards in their shelves. */
internal fun parseRecommendations(text: String): List<YtMusicApi.Track> {
    val root = parseJson(text) ?: return emptyList()
    return root.findShelves(
        "musicCarouselShelfRenderer",
        "musicImmersiveCarouselShelfRenderer",
        "musicShelfRenderer",
        "gridRenderer",
    ).flatMap { shelf ->
        (shelf.arrOrNull("contents") ?: shelf.arrOrNull("items")).orEmpty().mapNotNull { item ->
            item.objOrNull("musicTwoRowItemRenderer")?.recommendationCard()
                ?: item.objOrNull("musicResponsiveListItemRenderer")?.recommendationRow()
        }
    }.distinctBy(YtMusicApi.Track::rowKey)
}

private fun JsonObject.recommendationCard(): YtMusicApi.Track? {
    val title = twoRowTitle() ?: return null
    val endpoint = objOrNull("navigationEndpoint")
    val browseId = endpoint.objOrNull("browseEndpoint")?.strOrNull("browseId") ?: twoRowBrowseId()
    val subtitle = twoRowSubtitle().withoutRecommendationType()
    val thumbnail = twoRowThumbUrl()
    recommendationCollection(browseId, title, subtitle, thumbnail)?.let { return it }
    if (browseId?.startsWith("UC") == true) return null
    val watch = endpoint.objOrNull("watchEndpoint")
    val videoId = twoRowVideoId()
        ?: return recommendationCollection(twoRowPlaylistId(), title, subtitle, thumbnail)
    if (watch.isPodcastVideo()) return null
    return recommendationSong(videoId, title, subtitle, thumbnail)
}

private fun JsonObject.recommendationRow(): YtMusicApi.Track? {
    val columns = arrOrNull("flexColumns")
    val title = columns.titleText()?.takeIf(String::isNotBlank) ?: return null
    val subtitle = columns?.getOrNull(1)
        .objOrNull("musicResponsiveListItemFlexColumnRenderer")
        .objOrNull("text")
        .arrOrNull("runs").orEmpty().joinToString("") { it.strOrNull("text").orEmpty() }
        .withoutRecommendationType()
    val thumbnail = thumbUrl()
    val endpoint = objOrNull("navigationEndpoint")
    val browseId = endpoint.objOrNull("browseEndpoint")?.strOrNull("browseId")
    recommendationCollection(browseId, title, subtitle, thumbnail)?.let { return it }
    if (browseId?.startsWith("UC") == true) return null
    val watch = endpoint.objOrNull("watchEndpoint")
    val videoId = videoId() ?: watch.strOrNull("videoId")
        ?: return recommendationCollection(collectionId(), title, subtitle, thumbnail)
    if (columns.typeLabel() == "Episode" || watch.isPodcastVideo() ||
        musicVideoType() == "MUSIC_VIDEO_TYPE_PODCAST_EPISODE"
    ) return null
    return recommendationSong(videoId, title, subtitle, thumbnail, columns.albumText())
}

private fun recommendationCollection(
    browseId: String?,
    title: String,
    subtitle: String,
    thumbnail: String?,
): YtMusicApi.Track? {
    val sourceId = browseId ?: return null
    val id = sourceId.removePrefix("VL").takeIf(String::isNotBlank) ?: return null
    val type = when {
        id.startsWith("MPREb_") || id.startsWith("OLAK5uy_") -> OnlineSearchRowType.ALBUM
        sourceId.startsWith("VL") || id.startsWith("PL") || id.startsWith("RDCLAK") -> OnlineSearchRowType.PLAYLIST
        else -> return null
    }
    return YtMusicApi.Track(null, title, "", type, subtitle, thumbnail, collectionId = id)
}

private fun recommendationSong(videoId: String, title: String, subtitle: String, thumbnail: String?, album: String = "") =
    YtMusicApi.Track(
        videoId = videoId,
        title = title,
        artist = subtitle.substringBefore('•').substringBefore('·').trim(),
        type = OnlineSearchRowType.SONG,
        subtitle = subtitle,
        thumbUrl = thumbnail,
        album = album,
    )

private fun String.withoutRecommendationType(): String {
    val parts = split('•', '·', limit = 2)
    return if (parts.size == 2 && parts[0].trim() in setOf("Song", "Video", "Album", "Single", "Playlist")) {
        parts[1].trim()
    } else {
        trim()
    }
}

private fun JsonObject?.isPodcastVideo(): Boolean =
    objOrNull("watchEndpointMusicSupportedConfigs")
        .objOrNull("watchEndpointMusicConfig")
        .strOrNull("musicVideoType") == "MUSIC_VIDEO_TYPE_PODCAST_EPISODE"

/** One two-row card as a playable video row, or null when it names no video. */
private fun JsonObject.toVideoTrack(): YtMusicApi.Track? {
    val videoId = twoRowVideoId() ?: return null
    val title = twoRowTitle() ?: return null
    val subtitle = twoRowSubtitle()
    return YtMusicApi.Track(
        videoId = videoId,
        title = title,
        artist = videoArtist(subtitle),
        type = OnlineSearchRowType.VIDEO,
        subtitle = subtitle,
        thumbUrl = twoRowThumbUrl(),
        album = "",
        collectionId = null,
        artistBrowseId = null,
    )
}

/** One two-row card as an artist row, or null when it names no channel. */
private fun JsonObject.toArtistTrack(): YtMusicApi.Track? {
    val browseId = twoRowBrowseId()?.takeIf { it.startsWith("UC") } ?: return null
    val title = twoRowTitle() ?: return null
    return YtMusicApi.Track(
        videoId = null,
        title = title,
        artist = "",
        type = OnlineSearchRowType.ARTIST,
        subtitle = twoRowSubtitle(),
        thumbUrl = twoRowThumbUrl(),
        album = "",
        collectionId = null,
        artistBrowseId = browseId,
    )
}

/** The video's channel: the part of a video card's byline before the separator (" • views"). */
private fun videoArtist(subtitle: String): String {
    val name = subtitle.substringBefore(" • ").trim()
    return if (name != subtitle && name.isNotBlank()) name else ""
}

/** A two-row card's title, joined from its runs. */
private fun JsonObject.twoRowTitle(): String? =
    objOrNull("title")
        ?.arrOrNull("runs")
        ?.joinToString("") { it.strOrNull("text").orEmpty() }
        ?.takeIf(String::isNotBlank)

/** A two-row card's byline ("2020", "8.3M subscribers"), joined from its runs. */
private fun JsonObject.twoRowSubtitle(): String =
    objOrNull("subtitle")
        ?.arrOrNull("runs")
        ?.joinToString("") { it.strOrNull("text").orEmpty() }
        .orEmpty()

/** The channel or release a two-row card's title links to. */
private fun JsonObject.twoRowBrowseId(): String? =
    objOrNull("title")
        ?.arrOrNull("runs")
        ?.firstOrNull()
        ?.objOrNull("navigationEndpoint")
        ?.objOrNull("browseEndpoint")
        ?.strOrNull("browseId")

/** The video a two-row card plays, from its tap or its title link. */
private fun JsonObject.twoRowVideoId(): String? =
    objOrNull("navigationEndpoint")
        ?.objOrNull("watchEndpoint")
        ?.strOrNull("videoId")
        ?: objOrNull("title")
            ?.arrOrNull("runs")
            ?.firstOrNull()
            ?.objOrNull("navigationEndpoint")
            ?.objOrNull("watchEndpoint")
            ?.strOrNull("videoId")

/** The audio playlist a two-row card's play button opens, when it carries one. */
private fun JsonObject.twoRowPlaylistId(): String? =
    objOrNull("thumbnailOverlay")
        ?.objOrNull("musicItemThumbnailOverlayRenderer")
        ?.objOrNull("content")
        ?.objOrNull("musicPlayButtonRenderer")
        ?.objOrNull("playNavigationEndpoint")
        ?.let { endpoint ->
            endpoint.objOrNull("watchPlaylistEndpoint")?.strOrNull("playlistId")
                ?: endpoint.objOrNull("watchEndpoint")?.strOrNull("playlistId")
        }

/** A two-row card's thumbnail, from the renderer it actually uses. */
private fun JsonObject.twoRowThumbUrl(): String? =
    objOrNull("thumbnailRenderer")
        ?.objOrNull("musicThumbnailRenderer")
        ?.objOrNull("thumbnail")
        ?.arrOrNull("thumbnails")
        ?.lastOrNull()
        ?.strOrNull("url")
        ?.requestLargerThumbnail()

/**
 * Pulls the artists out of a charts response.
 *
 * The page is a stack of carousels — top songs, top artists, top videos — and they carry no
 * machine-readable identity, so the artist one is recognized by its shape: it is the first
 * carousel whose items are list rows rather than the two-row cards every playlist carousel uses.
 * That is YouTube's own cue, and it survives the shelves being reordered or a region adding
 * another chart. Rows name a channel, its avatar and its subscriber count; anything without a
 * channel id is dropped, since a tap on it could not be opened.
 *
 * Internal rather than private purely so the fixtures in the tests can exercise it.
 */
internal fun parseChartsArtists(text: String): List<YtMusicApi.Track> {
    val root = parseJson(text) ?: throw YtMusicException("Charts response was not JSON")
    val shelf = root
        .findCarousels()
        .firstOrNull { carousel ->
            carousel.arrOrNull("contents")
                ?.firstOrNull()
                ?.objOrNull("musicResponsiveListItemRenderer") != null
        }
        ?: throw YtMusicException("Charts response had no artists carousel")

    return shelf.arrOrNull("contents").orEmpty()
        .mapNotNull { item ->
            item.objOrNull("musicResponsiveListItemRenderer")?.let(::chartArtistRow)
        }
        .distinctBy(YtMusicApi.Track::rowKey)
}

internal fun parseChartsSongs(text: String): List<YtMusicApi.Track> {
    val root = parseJson(text) ?: throw YtMusicException("Charts response was not JSON")
    val shelf = root.findCarousels().firstOrNull {
        carouselTitle(it).contains("top songs", ignoreCase = true)
    } ?: return emptyList()
    return shelf.arrOrNull("contents").orEmpty()
        .mapNotNull { item ->
            item.objOrNull("musicTwoRowItemRenderer")?.toVideoTrack()
                ?: item.objOrNull("musicResponsiveListItemRenderer")
                    ?.let(::parseResponsiveRow)
                    ?.takeIf { it.videoId != null }
        }
        .distinctBy(YtMusicApi.Track::rowKey)
}

/**
 * Every carousel shelf in the tree, in document order.
 *
 * Depth-first, because the charts page nests its shelves a few wrappers down and the wrappers
 * themselves are not fixed.
 */
private fun JsonElement.findCarousels(): List<JsonObject> = findShelves("musicCarouselShelfRenderer")

private fun JsonElement.findShelves(vararg rendererNames: String): List<JsonObject> {
    val found = mutableListOf<JsonObject>()
    fun walk(element: JsonElement) {
        when (element) {
            is JsonObject -> {
                rendererNames.forEach { name -> element.objOrNull(name)?.let { found += it } }
                element.values.forEach(::walk)
            }
            is JsonArray -> element.forEach(::walk)
            else -> Unit
        }
    }
    walk(this)
    return found
}

/**
 * One charted artist, drawn as a ranked list row: the name in the first column, the subscriber
 * count in the second, the channel in the row's link.
 */
private fun chartArtistRow(item: JsonObject): YtMusicApi.Track? {
    val columns = item.arrOrNull("flexColumns")
    val name = columns.columnRunText(0)?.takeIf(String::isNotBlank) ?: return null
    val browseId = item.objOrNull("navigationEndpoint")
        ?.objOrNull("browseEndpoint")
        ?.strOrNull("browseId")
        ?.takeIf(String::isNotBlank) ?: return null
    return YtMusicApi.Track(
        videoId = null,
        title = name,
        artist = "",
        type = OnlineSearchRowType.ARTIST,
        subtitle = columns.columnRunText(1).orEmpty().substringBefore(' '),
        thumbUrl = item.thumbUrl(),
        album = "",
        collectionId = null,
        artistBrowseId = browseId,
    )
}

/** The text of the first run in a flex column, or null when the column is absent. */
private fun JsonArray?.columnRunText(index: Int): String? =
    this?.getOrNull(index)
        ?.objOrNull("musicResponsiveListItemFlexColumnRenderer")
        ?.objOrNull("text")
        ?.arrOrNull("runs")
        ?.firstOrNull()
        ?.strOrNull("text")

/**
 * One responsive list item — search's row or a shelf's row — or null when it is a dead end.
 *
 * Shared because YouTube renders both through the same renderer; only the presence of the
 * fields differs (search rows carry a type label, shelf rows usually carry only artists).
 */
private fun parseResponsiveRow(item: JsonElement): YtMusicApi.Track? {
    val columns = item.arrOrNull("flexColumns")
    val title = columns.titleText().orEmpty()
    if (title.isEmpty()) return null

    val videoId = item.videoId()
    val typeLabel = columns.typeLabel()
    val type = typeLabel.toRowType(videoId, item.musicVideoType()) ?: return null

    val browseId = item
        .objOrNull("navigationEndpoint")
        ?.objOrNull("browseEndpoint")
        ?.strOrNull("browseId")
    if (type == OnlineSearchRowType.ARTIST) {
        // The row's own link is the channel; without it there is nothing to resolve.
        if (browseId == null) return null
    } else if (videoId == null && item.collectionId() == null) {
        return null
    }

    val artist = columns.artistText()
    return YtMusicApi.Track(
        videoId = videoId,
        title = title,
        artist = artist,
        type = type,
        subtitle = listOfNotNull(
            typeLabel?.takeIf(String::isNotBlank),
            artist.takeIf(String::isNotBlank),
        ).joinToString(" · "),
        thumbUrl = item.thumbUrl(),
        album = columns.albumText(),
        collectionId = item.collectionId(),
        artistBrowseId = browseId.takeIf { type == OnlineSearchRowType.ARTIST },
    )
}

/** The row's identity for dedupe: whatever it points at, falling back to its name. */
private fun YtMusicApi.Track.rowKey(): String =
    videoId ?: collectionId ?: artistBrowseId ?: title

/**
 * The artist a top-result card points at, or null when the card is any other top result.
 *
 * A search that names a person answers with that person first, drawn not as a list row but
 * as the card above the list: the name, the audience line and the circular avatar sit on
 * the card itself, and its tap carries the same `UC…` channel a parsed artist row carries.
 * Reading them off the card is the one place an artist is not a `musicResponsiveListItem
 * Renderer`, so the rows loop asks this instead of pretending the card is a row. A card
 * whose tap is a watch (a song) or another browse id (an album) is skipped — nothing here
 * is built from those, and before this helper the artist card was skipped the same way,
 * which is how a search for an artist could come back with only their songs.
 */
private fun JsonObject.toCardArtistRow(): YtMusicApi.Track? {
    val endpoint = objOrNull("onTap")?.objOrNull("browseEndpoint") ?: return null
    val isArtist = endpoint
        .objOrNull("browseEndpointContextSupportedConfigs")
        ?.objOrNull("browseEndpointContextMusicConfig")
        ?.strOrNull("pageType") == "MUSIC_PAGE_TYPE_ARTIST"
    if (!isArtist) return null
    val browseId = endpoint.strOrNull("browseId") ?: return null
    val title = objOrNull("title")
        ?.arrOrNull("runs")
        ?.joinToString("") { it.strOrNull("text").orEmpty() }
        ?.takeIf(String::isNotBlank) ?: return null
    val subtitle = objOrNull("subtitle")
        ?.arrOrNull("runs")
        ?.joinToString("") { it.strOrNull("text").orEmpty() }
        .orEmpty()
    return YtMusicApi.Track(
        videoId = null,
        title = title,
        artist = "",
        type = OnlineSearchRowType.ARTIST,
        subtitle = subtitle,
        thumbUrl = thumbUrl(),
        album = "",
        collectionId = null,
        artistBrowseId = browseId,
    )
}

/**
 * The first shelf in the tree that carries items — see [parseBrowseTracks].
 *
 * Depth-first in document order, so "first" means the topmost shelf the page drew.
 */
private fun JsonElement.findShelf(): JsonObject? {
    when (this) {
        is JsonObject -> {
            val shelf = (get("musicPlaylistShelfRenderer") ?: get("musicShelfRenderer"))
                as? JsonObject
            if (shelf?.arrOrNull("contents")?.isNotEmpty() == true) return shelf
            values.forEach { child -> child.findShelf()?.let { return it } }
        }
        is JsonArray -> forEach { it.findShelf()?.let { return it } }
        // Literals and nulls hold no shelf to find.
        else -> Unit
    }
    return null
}

/**
 * Turns a player response into the stream URLs worth trying, best first — at most two.
 *
 * Prefers the muxed `formats` entry (audio+video in one mp4). YouTube's adaptive audio-only
 * URLs are often refused to non-browser/player clients (403) or behave inconsistently across
 * HTTP stacks, which leaves ExoPlayer buffering forever while a probe from this client looked
 * fine. The muxed URL is the broadly compatible one. The best adaptive audio/mp4 entry is kept
 * as fallback.
 *
 * Internal rather than private purely so the fixtures in the tests can exercise it;
 * [parsePlayerResponse] is the single-stream view the older tests pin.
 */
internal fun parsePlayerCandidates(text: String): List<YtMusicApi.Stream> {
    val root = parseJson(text) ?: throw YtMusicException("Player response was not JSON")

    val playability = root.objOrNull("playabilityStatus")
    if (playability?.strOrNull("status") != "OK") {
        val reason = playability?.strOrNull("reason") ?: "unavailable"
        throw YtMusicException("Video is $reason")
    }

    val streaming = root.objOrNull("streamingData")
    val durationMs = root.objOrNull("videoDetails")
        ?.strOrNull("lengthSeconds")
        ?.toLongOrNull()
        ?.times(1000L)
        ?: 0L

    val candidates = listOfNotNull(pickMuxed(streaming), pickAdaptive(streaming))
    if (candidates.isEmpty()) {
        throw YtMusicException("No direct stream URL (ciphered or absent)")
    }

    return candidates.mapNotNull { chosen ->
        val url = chosen.strOrNull("url") ?: return@mapNotNull null
        YtMusicApi.Stream(
            url = url,
            durationMs = durationMs,
            format = chosen.strOrNull("mimeType").orEmpty().toAudioFormat(),
        )
    }
}

/** The single-stream view of [parsePlayerCandidates] — the preferred candidate, always. */
internal fun parsePlayerResponse(text: String): YtMusicApi.Stream =
    parsePlayerCandidates(text).first()

/**
 * The best audio-only entry in `streamingData`, or null when none carries a plain URL.
 *
 * Both branches are filtered for `url` first: an entry behind a `signatureCipher` cannot be
 * opened and must not be offered as a candidate.
 */
private fun pickAdaptive(streaming: JsonObject?): JsonObject? {
    val audioOnly = streaming
        ?.arrOrNull("adaptiveFormats")
        .orEmpty()
        .filterIsInstance<JsonObject>()
        .filter {
            it.strOrNull("mimeType")?.startsWith("audio/") == true &&
                it.strOrNull("url") != null
        }

    val bestOf = { prefix: String ->
        audioOnly.filter { it.strOrNull("mimeType")?.startsWith(prefix) == true }
            .maxByOrNull { it.intOrNull("averageBitrate") ?: 0 }
    }

    // AAC first, Opus second — see parsePlayerCandidates.
    return bestOf("audio/mp4") ?: bestOf("audio/webm")
}

/** The muxed (audio+video) fallback entry — the one that carries a plain URL, if any do. */
private fun pickMuxed(streaming: JsonObject?): JsonObject? =
    streaming?.arrOrNull("formats").orEmpty().filterIsInstance<JsonObject>()
        .firstOrNull { it.strOrNull("url") != null }

private fun String.toAudioFormat(): AudioFormat = when {
    startsWith("audio/webm") -> AudioFormat.OPUS
    startsWith("audio/mp4") -> AudioFormat.M4A
    // What itag 18 actually is: AAC in an MP4 container under a name that says video, for
    // the video track riding along with the audio.
    startsWith("video/mp4") -> AudioFormat.M4A
    else -> AudioFormat.fromMimeType(substringBefore(';').trim())
}

/** Parses [text] as JSON, or null when it is anything else — an HTML error page, an empty body. */
private fun parseJson(text: String): JsonElement? =
    runCatching { Json.parseToJsonElement(text) }.getOrNull()

/** The joined text of the first flex column — the row's title. */
private fun JsonArray?.titleText(): String? =
    this?.firstOrNull()
        ?.objOrNull("musicResponsiveListItemFlexColumnRenderer")
        ?.objOrNull("text")
        ?.arrOrNull("runs")
        ?.joinToString("") { it.strOrNull("text").orEmpty() }

/**
 * The artists of the second flex column, joined the way any list of people is.
 *
 * Each artist is a run carrying a link to an `UC…` channel — the type label ("Song") and the
 * punctuation between names are unlinked runs, which is what separates them. Rows with no
 * linked names at all (some videos, odd uploads) fall back to the raw text after the label,
 * separators included, because showing the channel is still better than showing nothing.
 */
private fun JsonArray?.artistText(): String {
    val runs = this?.getOrNull(1)
        ?.objOrNull("musicResponsiveListItemFlexColumnRenderer")
        ?.objOrNull("text")
        ?.arrOrNull("runs")
        ?: return ""

    val linked = runs.mapNotNull { run ->
        val browseId = run
            .objOrNull("navigationEndpoint")
            ?.objOrNull("browseEndpoint")
            ?.strOrNull("browseId")
        if (browseId != null && browseId.startsWith("UC")) run.strOrNull("text") else null
    }
    if (linked.isNotEmpty()) return linked.joinToString(", ")

    return runs.drop(1)
        .joinToString("") { it.strOrNull("text").orEmpty() }
        .trim(' ', '·', '-', '|')
}

/**
 * The name of the album a shelf row links to — the run whose browse id is `MPREb…`,
 * YouTube Music's id for an album.
 *
 * Searched for by the link rather than by position: the column moves with the page (third
 * beside an artist on an album, fourth behind the play count on an artist's), and the link
 * is the one thing that says "this text is an album" rather than another playlist or the
 * channel again. Rows with no album shown — a search result, a video uploaded without one —
 * carry no such run at all, which is what leaves the field blank instead of guessing.
 */
private fun JsonArray?.albumText(): String {
    for (column in this ?: return "") {
        val runs = column
            .objOrNull("musicResponsiveListItemFlexColumnRenderer")
            ?.objOrNull("text")
            ?.arrOrNull("runs") ?: continue
        val album = runs.firstOrNull { run ->
            run.objOrNull("navigationEndpoint")
                ?.objOrNull("browseEndpoint")
                ?.strOrNull("browseId")
                ?.startsWith("MPREb_") == true
        } ?: continue
        return album.strOrNull("text").orEmpty()
    }
    return ""
}

/**
 * The type label at the head of the second flex column — "Song", "Album", "Artist" — or null
 * when the head is something else.
 *
 * Null for a linked first run (a row whose second column starts with a person) and for rows
 * that carry no label at all: a shelf row on a collection page lists artists directly, and
 * guessing a type from a name is how a person gets filtered as a genre.
 */
private fun JsonArray?.typeLabel(): String? {
    val run = this?.getOrNull(1)
        ?.objOrNull("musicResponsiveListItemFlexColumnRenderer")
        ?.objOrNull("text")
        ?.arrOrNull("runs")
        ?.firstOrNull() ?: return null
    if (run.objOrNull("navigationEndpoint") != null) return null
    return run.strOrNull("text")?.takeIf { it.isNotBlank() }
}

/**
 * The row's type, from its label — and only from its label when the label is one this app
 * knows. An unknown label with a video id is still a video (the conservative reading: it
 * plays as one), while an unknown label without one is nothing a tap could open, so the row
 * drops out. The video's own `musicVideoType` breaks the tie where a label is missing
 * entirely: `ATV` is catalog audio, anything else is an upload.
 */
private fun String?.toRowType(
    videoId: String?,
    musicVideoType: String?,
): OnlineSearchRowType? = when (this) {
    "Song" -> OnlineSearchRowType.SONG
    "Video" -> OnlineSearchRowType.VIDEO
    "Episode" -> OnlineSearchRowType.EPISODE
    "Album" -> OnlineSearchRowType.ALBUM
    "Single" -> OnlineSearchRowType.SINGLE
    "Playlist" -> OnlineSearchRowType.PLAYLIST
    "Artist" -> OnlineSearchRowType.ARTIST
    else -> when {
        videoId == null -> null
        musicVideoType == "MUSIC_VIDEO_TYPE_ATV" -> OnlineSearchRowType.SONG
        else -> OnlineSearchRowType.VIDEO
    }
}

/** The row's video id, from wherever this flavour of row keeps it. */
private fun JsonElement.videoId(): String? =
    objOrNull("playlistItemData")?.strOrNull("videoId")
        ?: objOrNull("overlay")
            ?.objOrNull("musicItemThumbnailOverlayRenderer")
            ?.objOrNull("content")
            ?.objOrNull("musicPlayButtonRenderer")
            ?.objOrNull("playNavigationEndpoint")
            ?.objOrNull("watchEndpoint")
            ?.strOrNull("videoId")
        ?: arrOrNull("flexColumns")
            ?.firstOrNull()
            ?.objOrNull("musicResponsiveListItemFlexColumnRenderer")
            ?.objOrNull("text")
            ?.arrOrNull("runs")
            ?.firstOrNull()
            ?.objOrNull("navigationEndpoint")
            ?.objOrNull("watchEndpoint")
            ?.strOrNull("videoId")

/** The playlist id an album, single or playlist row offers through its play button. */
private fun JsonElement.collectionId(): String? =
    objOrNull("overlay")
        ?.objOrNull("musicItemThumbnailOverlayRenderer")
        ?.objOrNull("content")
        ?.objOrNull("musicPlayButtonRenderer")
        ?.objOrNull("playNavigationEndpoint")
        ?.objOrNull("watchPlaylistEndpoint")
        ?.strOrNull("playlistId")

/** The video flavour the row's play button carries — see [toRowType]. */
private fun JsonElement.musicVideoType(): String? =
    objOrNull("overlay")
        ?.objOrNull("musicItemThumbnailOverlayRenderer")
        ?.objOrNull("content")
        ?.objOrNull("musicPlayButtonRenderer")
        ?.objOrNull("playNavigationEndpoint")
        ?.objOrNull("watchEndpoint")
        ?.objOrNull("watchEndpointMusicSupportedConfigs")
        ?.objOrNull("watchEndpointMusicConfig")
        ?.strOrNull("musicVideoType")

/**
 * The largest thumbnail the row offers, or null when it offers none.
 *
 * Largest rather than first because the list is ascending (60 → 120 → … → 544), and the
 * images are already what the row wants to show: square cover art, a 16:9 still cropped to
 * its content, an avatar pre-cut to a circle. Nothing here constructs a URL, which is why
 * no list thumbnail carries `hqdefault`'s letterbox bars. The chosen size is then re-asked
 * at "large" (see [requestLargerThumbnail]): even the biggest list thumb is sized for its
 * slot, and the internet page draws it much bigger than that.
 */
private fun JsonElement.thumbUrl(): String? =
    objOrNull("thumbnail")
        ?.objOrNull("musicThumbnailRenderer")
        ?.objOrNull("thumbnail")
        ?.arrOrNull("thumbnails")
        ?.lastOrNull()
        ?.strOrNull("url")
        ?.requestLargerThumbnail()

/**
 * The same artwork at a size worth showing it, served the way googleusercontent serves it.
 *
 * A list thumb arrives sized for the slot it filled — 60px or 120px on rows, 240px on an
 * avatar — and an internet page draws the biggest of those near full width, so what arrived
 * as 240 pixels delivers as a blur. The requested size lives in the URL's tail (`=w60-h60-l90
 * -rj` on a cover, `=s240-c-k-c0x00ffffff-no-rj` on an avatar), and the CDN serves any size
 * that tail asks for, so the tokens are bumped to [LARGE_ARTWORK_SIDE] square. A URL already
 * asking for at least that — an album cover at `=w544-h544-…`, a page header at `=w1500-…` —
 * is left alone rather than downscaled, and a thumbnail that is not a googleusercontent one
 * (an `hqdefault` still, say) is untouched: its size is fixed by its name, not its tail.
 */
private const val LARGE_ARTWORK_SIDE = 544

private fun String.requestLargerThumbnail(): String {
    var url = this
    if (!url.startsWith("http") || "googleusercontent" !in url) return url
    for ((token, pattern) in listOf(
        "w" to Regex("(?<=[=-])w\\d+"),
        "h" to Regex("(?<=[=-])h\\d+"),
        "s" to Regex("(?<=[=-])s\\d+"),
    )) {
        val match = pattern.find(url) ?: continue
        val side = match.value.drop(1).toIntOrNull() ?: continue
        if (side < LARGE_ARTWORK_SIDE) {
            url = url.replaceRange(match.range, "$token$LARGE_ARTWORK_SIDE")
        }
    }
    return url
}

private fun JsonElement?.objOrNull(key: String): JsonObject? =
    ((this as? JsonObject)?.get(key)) as? JsonObject

private fun JsonElement?.arrOrNull(key: String): JsonArray? =
    ((this as? JsonObject)?.get(key)) as? JsonArray

private fun JsonElement?.strOrNull(key: String): String? =
    ((this as? JsonObject)?.get(key) as? JsonPrimitive)?.contentOrNull

private fun JsonElement?.intOrNull(key: String): Int? =
    ((this as? JsonObject)?.get(key) as? JsonPrimitive)?.intOrNull
