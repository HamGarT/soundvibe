package com.hamgar.soundvibe.data.remote.lyrics

import com.hamgar.soundvibe.domain.model.LyricsSource
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import kotlinx.serialization.Serializable
import kotlinx.coroutines.delay

/**
 * Lyrics from api-lyrics.simpmusic.org — SimpMusic's community catalogue, and the one that
 * knows what YouTube is playing, which is what makes it the natural fallback for an internet
 * track in this app.
 *
 * Three live-service facts shape this provider, each verified against the API rather than
 * its documentation:
 *
 * - **It refuses anyone who does not look like the official client.** Every request without
 *   `User-Agent: SimpMusicLyrics/1.0` gets 403, browser UA included. That exact string is
 *   therefore sent on every call.
 * - **It rate-limits hard and shows its work**: `X-Rate-Limit-Remaining` counts down across
 *   a short window and the tenth request is answered with 429 plus
 *   `X-Rate-Limit-Retry-After-Seconds`. [RequestPacer] stays under the window, and a 429 is
 *   honoured once — wait what the header asks, ask again — before giving up.
 * - **Its search returns no lyrics.** Rows carry `videoId` and metadata only, so a device
 *   file needs two hops: search for the video, then fetch its words. An internet track
 *   already knows its video id and takes one.
 *
 * The response's `contributor` and `contributorEmail` fields are never decoded, stored or
 * logged: this app does not contribute, and a stranger's address has no business in its
 * database.
 */
internal class SimpmusicProvider(
    private val client: HttpClient,
    private val pacer: RequestPacer = RequestPacer(maxPerWindow = 8, windowMs = 10_000),
) : LyricsProvider {

    override val id: String = LyricsSource.SIMPMUSIC

    override suspend fun fetch(query: LyricsQuery): ProviderResult {
        if (query.title.isBlank()) return ProviderResult.NotFound

        // The video id is either given (an internet track, or one stored from an earlier
        // fetch) or found through the catalogue's own search.
        val videoId = query.videoId ?: when (val lookup = searchVideoId(query)) {
            is VideoLookup.Found -> lookup.videoId
            VideoLookup.Missing -> return ProviderResult.NotFound
            is VideoLookup.Unavailable -> return ProviderResult.Failed(lookup.reason)
        }
        return lyricsFor(videoId)
    }

    private suspend fun lyricsFor(videoId: String): ProviderResult {
        val outcome = paced("$BASE_URL/v1/$videoId") { response ->
            runCatching { response.body<SimpmusicEnvelope>() }.getOrNull()
                ?.data
                // A 200 with no words behind it is a not-found wearing a success envelope.
                ?.firstOrNull { !it.isEmpty }
                ?.let { Shot.Lyrics(it) }
                ?: Shot.Miss
        }
        return when (outcome) {
            is Shot.Lyrics -> ProviderResult.Found(
                ProviderLyrics(
                    source = id,
                    plain = outcome.track.plainLyric?.takeIf { it.isNotBlank() },
                    synced = outcome.track.syncedLyrics?.takeIf { it.isNotBlank() },
                    // Stored by the caller: the next fetch for a device file goes straight
                    // at this video instead of searching for it again.
                    videoId = videoId,
                ),
            )

            Shot.Miss -> ProviderResult.NotFound
            is Shot.RateLimited -> ProviderResult.Failed("simpmusic rate limited")
            is Shot.Broken -> ProviderResult.Failed(outcome.reason)
            is Shot.Candidates -> ProviderResult.Failed("lyrics endpoint answered with search rows")
        }
    }

    private suspend fun searchVideoId(query: LyricsQuery): VideoLookup {
        // The title alone: the service searches by substring, and a combined
        // "artist - title" string would only match a row that spells it exactly that way.
        // The candidate filter below does the rest of the work — artist and duration are
        // checked against every row that comes back.
        val outcome = paced("$BASE_URL/v1/search", "q" to query.title) { response ->
            runCatching { response.body<SimpmusicEnvelope>() }.getOrNull()
                ?.let { Shot.Candidates(it.data) }
                ?: Shot.Broken("simpmusic returned a body that is not an envelope")
        }

        val rows = when (outcome) {
            is Shot.Candidates -> outcome.items
            Shot.Miss -> return VideoLookup.Missing
            is Shot.RateLimited -> return VideoLookup.Unavailable("simpmusic rate limited")
            is Shot.Broken -> return VideoLookup.Unavailable(outcome.reason)
            is Shot.Lyrics -> return VideoLookup.Unavailable("search endpoint answered with lyrics")
        }

        val best = rows
            .filter { candidateMatches(query, it.songTitle.orEmpty(), it.artistName.orEmpty(), it.durationMs()) }
            .filter { !it.videoId.isNullOrBlank() }
            .minByOrNull { durationDistance(query, it.durationMs()) ?: Long.MAX_VALUE }
            ?.videoId

        return if (best == null) VideoLookup.Missing else VideoLookup.Found(best)
    }

    /**
     * One paced GET, retried once if the service rate-limits it — the wait and the second
     * attempt happen outside the pacing slot, so the retry does not consume this side's
     * allowance while waiting for theirs.
     *
     * [onBody] classifies a 200; [Shot.Miss] from it means the catalogue has nothing here.
     */
    private suspend fun paced(
        url: String,
        query: Pair<String, String>? = null,
        onBody: suspend (HttpResponse) -> Shot,
    ): Shot {
        val first = pacer.permit { shoot(url, query, onBody) }
        val shot = when (first) {
            is Shot.RateLimited -> {
                val waitSeconds = first.retryAfterSeconds
                    ?: return first
                delay(waitSeconds.coerceAtMost(MAX_RETRY_WAIT_SECONDS) * 1_000)
                pacer.permit { shoot(url, query, onBody) }
            }

            else -> first
        }
        return when (shot) {
            is Shot.RateLimited -> Shot.Broken("simpmusic rate limited again after waiting")
            else -> shot
        }
    }

    private suspend fun shoot(
        url: String,
        query: Pair<String, String>?,
        onBody: suspend (HttpResponse) -> Shot,
    ): Shot {
        val response = client.get(url) {
            header(HttpHeaders.UserAgent, USER_AGENT)
            query?.let { parameter(it.first, it.second) }
        }
        return when (response.status) {
            HttpStatusCode.OK -> onBody(response)
            HttpStatusCode.NotFound -> Shot.Miss
            HttpStatusCode.TooManyRequests ->
                Shot.RateLimited(response.headers[RETRY_AFTER_HEADER]?.toLongOrNull())

            HttpStatusCode.Forbidden -> Shot.Broken("simpmusic refused this client")
            else -> Shot.Broken("simpmusic HTTP ${response.status.value}")
        }
    }

    /* ── Outcomes ───────────────────────────────────────────────────────────── */

    /** What one call came back as, after status handling and (for 200) classification. */
    private sealed interface Shot {
        /** The lyrics endpoint naming a record that has words. */
        data class Lyrics(val track: SimpmusicTrack) : Shot

        /** The search endpoint's rows — metadata only, by design. */
        data class Candidates(val items: List<SimpmusicTrack>) : Shot

        /** 404, or a 200 whose payload has nothing in it. */
        data object Miss : Shot

        data class RateLimited(val retryAfterSeconds: Long?) : Shot
        data class Broken(val reason: String) : Shot
    }

    private sealed interface VideoLookup {
        data class Found(val videoId: String) : VideoLookup
        data object Missing : VideoLookup
        data class Unavailable(val reason: String) : VideoLookup
    }

    private companion object {
        const val BASE_URL = "https://api-lyrics.simpmusic.org"
        const val USER_AGENT = "SimpMusicLyrics/1.0"
        const val RETRY_AFTER_HEADER = "X-Rate-Limit-Retry-After-Seconds"

        /** What the service has been observed asking for (four seconds, then zero). A cap
         *  anyway: no lyric is worth hanging a track open for a minute. */
        const val MAX_RETRY_WAIT_SECONDS = 15L
    }
}

/* ── Wire types ────────────────────────────────────────────────────────────── */

/**
 * Both endpoints share one envelope: `data` is an **array** even for a direct fetch by video
 * id. All fields optional — the service grows new ones without telling anyone, and the shape
 * that matters is the lyric bodies.
 *
 * `contributor` and `contributorEmail` are deliberately not declared: `ignoreUnknownKeys`
 * drops them at decode time, which is as close to "never received them" as a JSON client can
 * get. See the class doc.
 */
@Serializable
internal data class SimpmusicEnvelope(
    val type: String? = null,
    val success: Boolean? = null,
    val data: List<SimpmusicTrack> = emptyList(),
)

@Serializable
internal data class SimpmusicTrack(
    val id: String? = null,
    val videoId: String? = null,
    val songTitle: String? = null,
    val artistName: String? = null,
    val albumName: String? = null,
    /** Whole seconds, unlike LRCLIB's float. */
    val durationSeconds: Int? = null,
    /** Singular here, plural on LRCLIB — a small trap for anyone unifying the two. */
    val plainLyric: String? = null,
    val syncedLyrics: String? = null,
    /** Word-level timing (`<mm:ss.xx>word` tags). Decoded only so the field's presence is
     *  part of the pinned shape; the app models lines, not words. */
    val richSyncLyrics: String? = null,
    val trackType: String? = null,
    val vote: Int? = null,
) {
    val isEmpty: Boolean get() = plainLyric.isNullOrBlank() && syncedLyrics.isNullOrBlank()

    fun durationMs(): Long? = durationSeconds?.let { it * 1_000L }
}
