package com.hamgar.soundvibe.data.repository

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import app.cash.sqldelight.coroutines.mapToOneOrNull
import com.hamgar.soundvibe.data.local.database.LyricDocumentQueries
import com.hamgar.soundvibe.data.local.database.LyricLineQueries
import com.hamgar.soundvibe.data.remote.lyrics.FetchedLyrics
import com.hamgar.soundvibe.data.remote.lyrics.RemoteLyricsFetcher
import com.hamgar.soundvibe.domain.model.LyricLine
import com.hamgar.soundvibe.domain.model.Lyrics
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.repository.LyricsRepository
import com.hamgar.soundvibe.domain.repository.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * How far a stored duration may differ from the track's and still count as the same recording.
 *
 * Not zero: MediaStore and AVFoundation round differently, and re-encoding or re-tagging a
 * file can shift its reported length by a few hundred milliseconds without changing what it
 * is. Two seconds is far tighter than the gap between any two songs that also share a title
 * and an artist.
 */
private const val DURATION_TOLERANCE_MS = 2_000L

/**
 * Lyrics for a song: whatever is stored, whichever catalogue originally supplied it, and —
 * when nothing is stored — whatever the remote catalogues will say.
 *
 * Reads are local and synchronous within their dispatcher; the one slow path is a fetch, and
 * it is fenced by [fetchMutex] so a screen scrolling through an album cannot fire a volley of
 * lookups for tracks nobody is looking at. The order on a read:
 *
 * 1. **Stored lines under this id.** Typed by the user, or fetched on an earlier visit.
 * 2. **A document under a previous id for the same recording** — the fingerprint repair,
 *    which now carries the origin over with the lines.
 * 3. **The remote catalogues**, when there is nothing at all: [RemoteLyricsFetcher] asks in
 *    the configured order and remembers a clean miss so scrolling back does not re-ask.
 *
 * There is one exception to "stored wins": a set of *untimed* lines with
 * [com.hamgar.soundvibe.domain.model.AppSettings.lyricsPreferSynced] on and
 * [com.hamgar.soundvibe.domain.model.AppSettings.lyricsDontOverwrite] off invites an upgrade
 * that asks specifically for timing. It stores only if timing comes back, so the words the
 * user already has are never traded for the same words without them.
 *
 * Still no `.lrc` sidecar reading — that needs a platform file reader next to [Song.uri] (see
 * the `data/metadata` seam in docs/ARCHITECTURE.md). When it arrives it becomes a *second*
 * source consulted before the fetch, rather than a replacement: a sidecar is what shipped with
 * the file, and this is what the person using the app decided it should say.
 */
class LyricsRepositoryImpl(
    private val lineQueries: LyricLineQueries,
    private val documentQueries: LyricDocumentQueries,
    private val fetcher: RemoteLyricsFetcher,
    private val settings: SettingsRepository,
) : LyricsRepository {

    /** One fetch at a time: [getLyrics] is called per song as a screen scrolls, and the
     *  providers pace themselves per client — serialising keeps that pacing honest. */
    private val fetchMutex = Mutex()

    override suspend fun getLyrics(song: Song): Lyrics = withContext(Dispatchers.Default) {
        val stored = storedLyrics(song)
        if (stored != null) {
            return@withContext if (canUpgrade(stored)) {
                fetchAndStore(song, requireSynced = true) ?: stored
            } else {
                stored
            }
        }

        fetchAndStore(song, requireSynced = false) ?: Lyrics.empty(song.id)
    }

    /**
     * SQLDelight notifies a query's listeners when a table it reads is written, so this
     * re-emits on save without anything having to tell it to — and on a provenance change
     * too, because the document half of the join is watched as well.
     */
    override fun observeLyrics(songId: String): Flow<Lyrics> = combine(
        lineQueries.selectForSong(songId)
            .asFlow()
            .mapToList(Dispatchers.Default),
        documentQueries.selectProvenance(songId)
            .asFlow()
            .mapToOneOrNull(Dispatchers.Default),
    ) { rows, provenance ->
        Lyrics(
            songId = songId,
            lines = rows.map { LyricLine(timestampMs = it.timestampMs, text = it.text) },
            source = provenance?.source,
        )
    }

    override suspend fun saveLyrics(song: Song, lines: List<LyricLine>): Unit =
        withContext(Dispatchers.Default) {
            lineQueries.transaction {
                // The origin survives edits: what is stored was fetched from somewhere even
                // after the words change, and overwriting the row would erase that along
                // with the metadata it shares.
                val provenance = documentQueries.selectProvenance(song.id).executeAsOneOrNull()
                lineQueries.deleteForSong(song.id)
                lines.forEachIndexed { index, line ->
                    lineQueries.insertLine(
                        songId = song.id,
                        lineIndex = index.toLong(),
                        timestampMs = line.timestampMs,
                        text = line.text,
                    )
                }
                documentQueries.upsert(
                    songId = song.id,
                    title = song.title,
                    artist = song.artist,
                    durationMs = song.durationMs,
                    source = provenance?.source,
                    videoId = provenance?.videoId,
                )
            }
        }

    /* ── the fetch path ─────────────────────────────────────────────────────── */

    /**
     * The song's lines from wherever they are, or null when it genuinely has none — the
     * signal for [getLyrics] that the catalogues are worth asking.
     */
    private fun storedLyrics(song: Song): Lyrics? {
        val direct = linesFor(song.id)
        if (direct.isNotEmpty()) {
            return Lyrics(songId = song.id, lines = direct, source = provenanceFor(song.id))
        }

        // Nothing under this id. Either the song genuinely has no lyrics, or its id moved out
        // from under a document that does — which the fingerprint can tell apart.
        val adopted = adoptByFingerprint(song)
        if (adopted.isNotEmpty()) {
            return Lyrics(songId = song.id, lines = adopted, source = provenanceFor(song.id))
        }
        return null
    }

    /**
     * Whether the stored set is one a timed fetch could improve on: untimed lines, with the
     * user's settings saying timing is wanted and stored words may be replaced.
     *
     * Timed lines never qualify — there is nothing to add — and neither do untimed ones under
     * the defaults, where what is stored is what the user decided it should be.
     */
    private fun canUpgrade(stored: Lyrics): Boolean {
        val current = settings.settings.value
        return !current.lyricsDontOverwrite &&
            current.lyricsPreferSynced &&
            stored.lines.none(LyricLine::isTimed)
    }

    /** Asks the catalogues and stores the answer, or returns null when they had nothing. */
    private suspend fun fetchAndStore(song: Song, requireSynced: Boolean): Lyrics? =
        fetchMutex.withLock {
            // Another screen may have fetched this song while this one queued; its document
            // is as good as anything this call would find.
            val meanwhile = linesFor(song.id)
            if (meanwhile.isNotEmpty() && !requireSynced) {
                return@withLock Lyrics(songId = song.id, lines = meanwhile, source = provenanceFor(song.id))
            }

            val fetched = fetcher.fetch(song, requireSynced) ?: return@withLock null
            store(song, fetched)
            Lyrics(songId = song.id, lines = fetched.lines, source = fetched.source)
        }

    private fun store(song: Song, fetched: FetchedLyrics) {
        lineQueries.transaction {
            lineQueries.deleteForSong(song.id)
            fetched.lines.forEachIndexed { index, line ->
                lineQueries.insertLine(
                    songId = song.id,
                    lineIndex = index.toLong(),
                    timestampMs = line.timestampMs,
                    text = line.text,
                )
            }
            documentQueries.upsert(
                songId = song.id,
                title = song.title,
                artist = song.artist,
                durationMs = song.durationMs,
                source = fetched.source,
                videoId = fetched.videoId,
            )
        }
    }

    private fun provenanceFor(songId: String): String? =
        documentQueries.selectProvenance(songId).executeAsOneOrNull()?.source

    private fun linesFor(songId: String): List<LyricLine> =
        lineQueries.selectForSong(songId).executeAsList().map {
            LyricLine(timestampMs = it.timestampMs, text = it.text)
        }

    /**
     * Finds a document written against a different id for the same recording, and moves it
     * onto [song]'s current id — origin included, so the label and the stored video travel
     * with the words they describe.
     *
     * Moved rather than copied, so the stale rows do not linger and match again later. The
     * repair is a one-off: after this, the ordinary lookup by id finds it.
     */
    private fun adoptByFingerprint(song: Song): List<LyricLine> {
        val previousId = documentQueries.selectByFingerprint(
            title = song.title,
            artist = song.artist,
            durationMs = song.durationMs - DURATION_TOLERANCE_MS,
            durationMs_ = song.durationMs + DURATION_TOLERANCE_MS,
        ).executeAsOneOrNull() ?: return emptyList()

        if (previousId == song.id) return emptyList()

        val lines = linesFor(previousId)
        if (lines.isEmpty()) {
            // A document row with no lines behind it — nothing to adopt, and it should not be
            // left to match again on the next lookup.
            documentQueries.deleteForSong(previousId)
            return emptyList()
        }

        val provenance = documentQueries.selectProvenance(previousId).executeAsOneOrNull()
        lineQueries.transaction {
            lineQueries.deleteForSong(previousId)
            documentQueries.deleteForSong(previousId)
            lines.forEachIndexed { index, line ->
                lineQueries.insertLine(
                    songId = song.id,
                    lineIndex = index.toLong(),
                    timestampMs = line.timestampMs,
                    text = line.text,
                )
            }
            documentQueries.upsert(
                songId = song.id,
                title = song.title,
                artist = song.artist,
                durationMs = song.durationMs,
                source = provenance?.source,
                videoId = provenance?.videoId,
            )
        }
        return lines
    }
}
