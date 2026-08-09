package com.hamgar.soundvibe.data.repository

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import com.hamgar.soundvibe.data.local.database.LyricDocumentQueries
import com.hamgar.soundvibe.data.local.database.LyricLineQueries
import com.hamgar.soundvibe.domain.model.LyricLine
import com.hamgar.soundvibe.domain.model.Lyrics
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.repository.LyricsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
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
 * Lyrics the user typed, stored in the app's database.
 *
 * Still no `.lrc` sidecar reading — that needs a platform file reader next to [Song.uri] (see
 * the `data/metadata` seam in docs/ARCHITECTURE.md). When it arrives it becomes a *second*
 * source consulted before this one, rather than a replacement: a sidecar is what shipped with
 * the file, and this is what the person using the app decided it should say.
 */
class LyricsRepositoryImpl(
    private val lineQueries: LyricLineQueries,
    private val documentQueries: LyricDocumentQueries,
) : LyricsRepository {

    override suspend fun getLyrics(song: Song): Lyrics = withContext(Dispatchers.Default) {
        val direct = linesFor(song.id)
        if (direct.isNotEmpty()) return@withContext Lyrics(songId = song.id, lines = direct)

        // Nothing under this id. Either the song genuinely has no lyrics, or its id moved out
        // from under a document that does — which the fingerprint can tell apart.
        val adopted = adoptByFingerprint(song)
        Lyrics(songId = song.id, lines = adopted)
    }

    /**
     * SQLDelight notifies a query's listeners when a table it reads is written, so this
     * re-emits on save without anything having to tell it to.
     */
    override fun observeLyrics(songId: String): Flow<Lyrics> =
        lineQueries.selectForSong(songId)
            .asFlow()
            .mapToList(Dispatchers.Default)
            .map { rows ->
                Lyrics(
                    songId = songId,
                    lines = rows.map { LyricLine(timestampMs = it.timestampMs, text = it.text) },
                )
            }

    override suspend fun saveLyrics(song: Song, lines: List<LyricLine>): Unit =
        withContext(Dispatchers.Default) {
            lineQueries.transaction {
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
                )
            }
        }

    private fun linesFor(songId: String): List<LyricLine> =
        lineQueries.selectForSong(songId).executeAsList().map {
            LyricLine(timestampMs = it.timestampMs, text = it.text)
        }

    /**
     * Finds a document written against a different id for the same recording, and moves it
     * onto [song]'s current id.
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
            )
        }
        return lines
    }
}
