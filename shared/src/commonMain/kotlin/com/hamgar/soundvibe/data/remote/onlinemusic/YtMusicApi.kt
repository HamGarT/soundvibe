package com.hamgar.soundvibe.data.remote.onlinemusic

import com.hamgar.soundvibe.domain.model.AudioFormat
import io.ktor.client.HttpClient
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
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

/**
 * YouTube Music's private InnerTube API: search, and the stream behind one of its videos.
 *
 * Written against the wire format rather than a library, because every Android client for
 * this service pins it down to a conversation between two endpoints — and because the app
 * only needs those two. A third-party library would be another dependency, another set of
 * version bumps when YouTube changes a field name, and (for the popular ones) a licence the
 * app does not want on its classpath.
 *
 * Two contexts, on purpose. Search runs as `WEB_REMIX` — the YouTube Music web app — because
 * that flavour answers with the music-shaped result list (title, artist, plays) instead of
 * the general YouTube one. The player runs as `ANDROID`, because that is the client whose
 * responses carry a plain, unciphered stream URL: the web client would hand back a
 * `signatureCipher` that can only be opened by running YouTube's obfuscated player JS, which
 * this app has no interpreter for. The Android client is also honest about what this is —
 * the user agent below is the real one, and a browser UA would be turned away.
 *
 * Both shapes are frozen fixtures in the tests: [parseSearchResponse] and
 * [parsePlayerResponse] are where the format knowledge lives, and they do not care which
 * client asked.
 */
class YtMusicApi(private val client: HttpClient) {

    /** One row of search results, with everything the screen shows on it. */
    data class Track(
        val videoId: String,
        val title: String,
        val artist: String,
    )

    /**
     * A playable stream and the facts search could not know.
     *
     * [url] is live: it points at a googlevideo host with an `expire` parameter a few hours
     * out, so it is fetched for one play and never stored — see
     * [com.hamgar.soundvibe.domain.repository.OnlineMusicRepository.resolveStream].
     */
    data class Stream(
        val url: String,
        val durationMs: Long,
        val format: AudioFormat,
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

    /**
     * The live stream for one video id.
     *
     * @throws YtMusicException when the video cannot be played (region-blocked, removed,
     * age-restricted) or answers without a direct URL.
     */
    suspend fun player(videoId: String): Stream {
        val response = client.post(PLAYER_URL) {
            contentType(ContentType.Application.Json)
            header("User-Agent", ANDROID_USER_AGENT)
            // Keeps the response to the fields asked for; the Android client documents it as
            // the current format version, and omitting it has been observed to widen replies.
            header("X-Goog-Api-Format-Version", "2")
            setBody(playerRequest(videoId))
        }
        if (response.status.value !in 200..299) {
            throw YtMusicException("Player failed: HTTP ${response.status.value}")
        }
        return parsePlayerResponse(response.bodyAsText())
    }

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

    private fun playerRequest(videoId: String): String = buildJsonObject {
        putJsonObject("context") {
            putJsonObject("client") {
                put("clientName", "ANDROID")
                put("clientVersion", ANDROID_CLIENT_VERSION)
                put("androidSdkVersion", 34)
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
        const val PLAYER_URL = "https://www.youtube.com/youtubei/v1/player?prettyPrint=false"
        const val WEB_REMIX_VERSION = "1.20250310.01.00"
        const val ANDROID_CLIENT_VERSION = "20.10.38"
        const val WEB_USER_AGENT = "Mozilla/5.0"
        const val ANDROID_USER_AGENT =
            "com.google.android.youtube/20.10.38 (Linux; U; Android 14) gzip"
    }
}

/** Raised when YouTube Music fails a request or changes the shape of an answer. */
class YtMusicException(message: String) : Exception(message)

/**
 * Pulls the playable rows out of a search response.
 *
 * The response is a tree of optional wrappers three deep before it reaches anything useful,
 * so every step here is a nullable lookup: a section that is a shelf rather than a list, a
 * row that is an artist rather than a track, a run with no link in it — each is skipped, not
 * fatal. The one thing a row must have to become a [YtMusicApi.Track] is a video id: albums,
 * artists and playlists carry none, and a video is what the player can actually open.
 *
 * Internal rather than private purely so the fixtures in the tests can exercise it.
 */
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
            val item = section
                .objOrNull("itemSectionRenderer")
                ?.arrOrNull("contents")
                ?.firstOrNull()
                ?.objOrNull("musicResponsiveListItemRenderer") ?: continue

            val videoId = item.objOrNull("playlistItemData")?.strOrNull("videoId") ?: continue
            val columns = item.arrOrNull("flexColumns")
            val title = columns.titleText() ?: continue
            if (title.isEmpty()) continue

            add(
                YtMusicApi.Track(
                    videoId = videoId,
                    title = title,
                    artist = columns.artistText(),
                ),
            )
        }
    }

    // The same track can appear as both the top card's list row and a normal row. LazyColumn
    // keys on the id, where a repeat is a crash rather than an inconvenience.
    return tracks.distinctBy(YtMusicApi.Track::videoId)
}

/**
 * Turns a player response into the one URL the platform players can open.
 *
 * Prefers `audio/mp4` (AAC) over `audio/webm` (Opus) at the highest bitrate offered: mp4 is
 * what both ExoPlayer and AVPlayer play without a codec surprise, while webm/Opus would work
 * on Android and fail silently on iOS. The muxed `formats` list — audio and video together —
 * is the last resort, for uploads that offer nothing else; it plays, it just pulls video
 * pixels nobody will see.
 */
internal fun parsePlayerResponse(text: String): YtMusicApi.Stream {
    val root = parseJson(text) ?: throw YtMusicException("Player response was not JSON")

    val playability = root.objOrNull("playabilityStatus")
    if (playability?.strOrNull("status") != "OK") {
        val reason = playability?.strOrNull("reason") ?: "unavailable"
        throw YtMusicException("Video is $reason")
    }

    val chosen = pickFormat(root.objOrNull("streamingData"))
        ?: throw YtMusicException("No direct stream URL (ciphered or absent)")
    val url = chosen.strOrNull("url")
        ?: throw YtMusicException("No direct stream URL (ciphered or absent)")

    val durationMs = root.objOrNull("videoDetails")
        ?.strOrNull("lengthSeconds")
        ?.toLongOrNull()
        ?.times(1000L)
        ?: 0L

    return YtMusicApi.Stream(
        url = url,
        durationMs = durationMs,
        format = chosen.strOrNull("mimeType").orEmpty().toAudioFormat(),
    )
}

/** The best audio entry in `streamingData`, or null when every one of them is unusable. */
private fun pickFormat(streaming: JsonObject?): JsonObject? {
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

    // AAC first, Opus second — see parsePlayerResponse.
    val muxed = streaming?.arrOrNull("formats").orEmpty().filterIsInstance<JsonObject>()
    return bestOf("audio/mp4")
        ?: bestOf("audio/webm")
        ?: muxed.firstOrNull { it.strOrNull("url") != null }
}

private fun String.toAudioFormat(): AudioFormat = when {
    startsWith("audio/webm") -> AudioFormat.OPUS
    startsWith("audio/mp4") -> AudioFormat.M4A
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

private fun JsonElement?.objOrNull(key: String): JsonObject? =
    ((this as? JsonObject)?.get(key)) as? JsonObject

private fun JsonElement?.arrOrNull(key: String): JsonArray? =
    ((this as? JsonObject)?.get(key)) as? JsonArray

private fun JsonElement?.strOrNull(key: String): String? =
    ((this as? JsonObject)?.get(key) as? JsonPrimitive)?.contentOrNull

private fun JsonElement?.intOrNull(key: String): Int? =
    ((this as? JsonObject)?.get(key) as? JsonPrimitive)?.intOrNull
