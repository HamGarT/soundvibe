package com.hamgar.soundvibe.data.remote.lyrics

import com.hamgar.soundvibe.domain.model.LyricsSource
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import kotlinx.serialization.Serializable
import kotlin.math.round

/**
 * Lyrics from lrclib.net — the primary provider: open, read-only, no key, and its catalogue
 * is keyed by exactly what the app already knows about a file.
 *
 * Two calls, in order:
 *
 * 1. **`/api/get`** — an exact lookup, narrowed by album and by the file's duration when
 *    known. The response is re-checked against the duration anyway: the live index carries
 *    rows whose durations are nonsense, and believing one would save the wrong recording's
 *    words against the song.
 * 2. **`/api/search`** — only when the exact lookup misses (404), because the album or the
 *    duration window was off. Every row is then put through the same matcher; the closest
 *    recording wins, ties going to the row that actually has timing.
 *
 * Requests are paced below the service's documented five per second rather than left to be
 * rate-limited: a 429 is reported as [ProviderResult.Failed] and the resolver simply moves
 * to the next provider, which is a better answer than sleeping on this one.
 */
internal class LrclibProvider(
    private val client: HttpClient,
    private val pacer: RequestPacer = RequestPacer(maxPerWindow = 4, windowMs = 1_000),
) : LyricsProvider {

    override val id: String = LyricsSource.LRCLIB

    override suspend fun fetch(query: LyricsQuery): ProviderResult {
        if (query.title.isBlank()) return ProviderResult.NotFound

        // /api/get wants an artist, so without one the exact lookup cannot be asked at all
        // and search becomes the only entry point.
        if (query.artist.isNotBlank()) {
            when (val exact = get(query)) {
                is ProviderResult.Found -> return exact
                is ProviderResult.Failed -> return exact
                ProviderResult.NotFound -> Unit // Wrong album or window — search may still know it.
            }
        }
        return search(query)
    }

    private suspend fun get(query: LyricsQuery): ProviderResult = pacer.permit {
        val response = client.get("$BASE_URL/api/get") {
            header(HttpHeaders.UserAgent, USER_AGENT)
            parameter("track_name", query.title)
            parameter("artist_name", query.artist)
            if (query.album.isNotBlank()) parameter("album_name", query.album)
            query.durationSeconds()?.let { parameter("duration", it) }
        }

        when (response.status) {
            HttpStatusCode.OK -> {
                val track = runCatching { response.body<LrclibTrack>() }.getOrNull()
                    ?: return@permit ProviderResult.Failed("lrclib returned a body that is not a track")
                track.toProviderResult(id, query)
            }

            HttpStatusCode.NotFound -> ProviderResult.NotFound
            HttpStatusCode.TooManyRequests -> ProviderResult.Failed("lrclib rate limited")
            else -> ProviderResult.Failed("lrclib HTTP ${response.status.value}")
        }
    }

    private suspend fun search(query: LyricsQuery): ProviderResult = pacer.permit {
        val response = client.get("$BASE_URL/api/search") {
            header(HttpHeaders.UserAgent, USER_AGENT)
            parameter("track_name", query.title)
            if (query.artist.isNotBlank()) parameter("artist_name", query.artist)
        }

        when (response.status) {
            HttpStatusCode.OK -> {
                val rows = runCatching { response.body<List<LrclibTrack>>() }.getOrNull()
                    ?: return@permit ProviderResult.Failed("lrclib returned a body that is not a list")
                val best = rows
                    .filter { candidateMatches(query, it.trackName.orEmpty(), it.artistName.orEmpty(), it.durationMs()) }
                    .filterNot { it.instrumental == true }
                    .filter { !it.isEmpty }
                    .minWithOrNull(
                        compareBy(
                            { durationDistance(query, it.durationMs()) ?: Long.MAX_VALUE },
                            // Same recording filed twice — the row that can actually be
                            // synced beats the one that cannot.
                            { if (it.syncedLyrics.isNullOrBlank()) 1 else 0 },
                        ),
                    )
                when {
                    best == null -> ProviderResult.NotFound
                    else -> ProviderResult.Found(best.toProviderLyrics(id))
                }
            }

            // The catalogue has no such track; the service says so with an empty array.
            HttpStatusCode.NotFound -> ProviderResult.NotFound
            HttpStatusCode.TooManyRequests -> ProviderResult.Failed("lrclib rate limited")
            else -> ProviderResult.Failed("lrclib HTTP ${response.status.value}")
        }
    }

    /** LRCLIB counts in whole seconds, rounded from the file — never truncated, so a
     *  229.6-second file is not looked up as a 229-second one. */
    private fun LyricsQuery.durationSeconds(): Long? =
        if (durationMs <= 0L) null else round(durationMs / 1_000.0).toLong()

    private companion object {
        const val BASE_URL = "https://lrclib.net"
        const val USER_AGENT = "Soundvibe/1.0 (https://github.com/HamGarT/soundvibe)"
    }
}

/* ── Wire types ────────────────────────────────────────────────────────────── */

/**
 * Every field LRCLIB answers with, all optional because the service adds them as its index
 * grows. `lyricsfile` (a YAML rendition with per-line start and end milliseconds) and
 * `hasWordSync` are decoded only so their presence is part of what the fixtures pin — the
 * app reads `syncedLyrics`, the one format both providers share.
 */
@Serializable
internal data class LrclibTrack(
    val id: Long? = null,
    val name: String? = null,
    val trackName: String? = null,
    val artistName: String? = null,
    val albumName: String? = null,
    /** Seconds, as a float — `230.0`. */
    val duration: Double? = null,
    val instrumental: Boolean? = null,
    val hasWordSync: Boolean? = null,
    val plainLyrics: String? = null,
    val syncedLyrics: String? = null,
    val lyricsfile: String? = null,
) {
    val isEmpty: Boolean get() = plainLyrics.isNullOrBlank() && syncedLyrics.isNullOrBlank()

    fun durationMs(): Long? = duration?.let { (it * 1_000).toLong() }

    fun toProviderLyrics(source: String) = ProviderLyrics(
        source = source,
        plain = plainLyrics?.takeIf { it.isNotBlank() },
        synced = syncedLyrics?.takeIf { it.isNotBlank() },
    )

    /**
     * The answer to an exact lookup, re-validated against the file's duration before it is
     * believed. `Found` only when there are words; an instrumental or a lyric-less row is
     * the same as no row at all.
     */
    fun toProviderResult(source: String, query: LyricsQuery): ProviderResult = when {
        instrumental == true -> ProviderResult.NotFound
        isEmpty -> ProviderResult.NotFound
        !durationMatches(query, durationMs()) -> ProviderResult.NotFound
        else -> ProviderResult.Found(toProviderLyrics(source))
    }
}
