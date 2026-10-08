package com.hamgar.soundvibe.data.remote.lyrics

import com.hamgar.soundvibe.domain.model.LyricLine
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.repository.SettingsRepository
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.TimeSource

/**
 * A provider's answer, made whole: the lines to store plus where they came from.
 *
 * [source] and [videoId] travel with the words from the moment they are fetched rather than
 * being recovered later, because they are only knowable at this point — the provider that
 * had to search for a video id is the one that learned it, and by the time a document is
 * being read the search that found it is long gone.
 */
data class FetchedLyrics(
    val source: String,
    val lines: List<LyricLine>,
    val videoId: String?,
)

/**
 * Asks the providers in turn and turns the first real answer into lines for the song.
 *
 * Three duties beyond the loop itself:
 *
 * - **Order.** [LyricsProviderOrder] picks which provider leads; the other follows. The
 *   declared order of [providers] breaks any tie between the rest.
 * - **Forgetting a miss.** "The catalogues have no such song" is worth remembering for a
 *   while — a scroll past the same track should not re-ask both services — but only for a
 *   while: catalogues grow, and a negative answer must expire. A *failure*, though, is never
 *   remembered: that says only that this call got no answer, and holding it against the song
 *   would cement an outage as a fact about it.
 * - **Staying alive.** A provider that throws despite its contract fails only its own turn;
 *   cancellation still stops everything, as it must.
 *
 * The negative cache's key carries [requireSynced] deliberately. The upgrade path — untimed
 * lines being offered for timing — re-runs on every read while its conditions hold, and
 * without a distinct key for "no *timed* lyrics exist here" it would re-ask both services
 * forever against providers that only ever had the plain text.
 */
class RemoteLyricsFetcher(
    private val settings: SettingsRepository,
    private val providers: List<LyricsProvider>,
    now: (() -> Long)? = null,
) {
    private val origin = TimeSource.Monotonic.markNow()
    private val now: () -> Long = now ?: { origin.elapsedNow().inWholeMilliseconds }

    /** songId + requireSynced → when the miss stops being believed. */
    private val negative = mutableMapOf<Pair<String, Boolean>, Long>()
    private val negativeMutex = Mutex()

    /**
     * The song's lyrics from the first provider that has them, or null when none does.
     *
     * [requireSynced] asks specifically for *timed* lines: providers that can only answer
     * with plain text are passed over rather than mistaken for success, so the caller's
     * "some lines, none of them timed" condition cannot survive a fetch that satisfied it
     * with untimed words. Only the caller that asked that way is blocked afterwards — a
     * later plain fetch still consults the catalogues.
     */
    suspend fun fetch(song: Song, requireSynced: Boolean = false): FetchedLyrics? {
        val key = song.id to requireSynced
        if (isNegativeCached(key)) return null

        val query = LyricsQuery.from(song)
        if (query.title.isBlank()) return null

        val preferSynced = settings.settings.value.lyricsPreferSynced
        var failed = false

        for (provider in orderedProviders()) {
            val result = try {
                provider.fetch(query)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                failed = true
                ProviderResult.Failed(error.message ?: error::class.simpleName.orEmpty())
            }

            when (result) {
                is ProviderResult.Found -> {
                    if (result.lyrics.isEmpty) {
                        // Claimed a hit with nothing in it — a broken answer, not a miss.
                        failed = true
                        continue
                    }
                    val parsed = result.lyrics.toLyrics(song.id, preferSynced)
                    when {
                        // Unparseable bodies are broken answers too: remembering them would
                        // stop a second provider from ever being tried again.
                        parsed.lines.isEmpty() -> failed = true

                        requireSynced && parsed.lines.none(LyricLine::isTimed) -> Unit // Keep asking.

                        else -> return FetchedLyrics(
                            source = result.lyrics.source,
                            lines = parsed.lines,
                            videoId = result.lyrics.videoId,
                        )
                    }
                }

                ProviderResult.NotFound -> Unit
                is ProviderResult.Failed -> failed = true
            }
        }

        // Only a clean sweep of definitive answers is remembered — if anything failed, the
        // catalogues were not actually heard from and the next read should ask again.
        if (!failed) rememberMiss(key)
        return null
    }

    /** Declared order after the chosen preference — [sortedBy] is stable, so ties keep it. */
    private fun orderedProviders(): List<LyricsProvider> {
        val preferred = settings.settings.value.lyricsProviderOrder.preferredId
        return providers.sortedBy { provider -> if (provider.id == preferred) 0 else 1 }
    }

    private suspend fun isNegativeCached(key: Pair<String, Boolean>): Boolean =
        negativeMutex.withLock {
            val expiry = negative[key] ?: return@withLock false
            if (expiry <= now()) {
                negative.remove(key)
                false
            } else {
                true
            }
        }

    private suspend fun rememberMiss(key: Pair<String, Boolean>) = negativeMutex.withLock {
        // Opportunistic sweep: sessions are long and every song read can come through here,
        // so the map never keeps more than the misses still worth believing.
        negative.entries.removeAll { (_, expiry) -> expiry <= now() }
        negative[key] = now() + NEGATIVE_CACHE_MS
    }

    private companion object {
        /**
         * How long "not found" is believed — fifteen minutes.
         *
         * Long enough that browsing one album does not re-ask services about the same five
         * tracks; short enough that a song uploaded moments ago is not locked out until the
         * app restarts.
         */
        const val NEGATIVE_CACHE_MS = 15L * 60L * 1_000L
    }
}
