package com.hamgar.soundvibe.data.remote.lyrics

import com.hamgar.soundvibe.domain.model.LyricLine
import com.hamgar.soundvibe.domain.model.Lyrics
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.model.videoId

/**
 * What a provider is asked to find.
 *
 * Built from the app's own [Song], which is the point: the duration comes from the real file
 * rather than from a tag someone retyped, and it is what keeps a provider from answering
 * with the wrong recording of a common title. [videoId] is only ever set for an internet
 * track — its id *is* the video — and is what lets SimpMusic skip its search entirely.
 */
data class LyricsQuery(
    val title: String,
    val artist: String,
    val album: String,
    /** From the file itself; `0` when genuinely unknown, in which case no duration check is made. */
    val durationMs: Long,
    /** The YouTube video id of an internet track, or null for a file on the device. */
    val videoId: String? = null,
) {
    companion object {
        fun from(song: Song) = LyricsQuery(
            title = song.title,
            artist = song.artist,
            album = song.album,
            durationMs = song.durationMs,
            videoId = song.videoId,
        )
    }
}

/**
 * A provider's answer, before parsing: the two bodies as the service sent them.
 *
 * Raw text rather than parsed lines so the provider stays a *fetching* concern — it decides
 * which record is the right one, and [toLyrics] decides what a document looks like. Keeping
 * both bodies here is what makes [preferSynced] a setting rather than a provider quirk.
 *
 * [videoId] is carried back when a provider had to search to find the track (SimpMusic keys
 * everything by video), so the match can be stored and the next fetch skips the search.
 */
data class ProviderLyrics(
    /** The provider's own id — stored as the document's source and shown as the label. */
    val source: String,
    /** Untimed lines, newline-separated, or null when the provider had none. */
    val plain: String? = null,
    /** Line-timed LRC text, or null when the provider had none. */
    val synced: String? = null,
    /** The video the words were found under, when it is not already the song's id. */
    val videoId: String? = null,
) {
    val isEmpty: Boolean get() = plain.isNullOrBlank() && synced.isNullOrBlank()
}

/**
 * The outcome of one provider's attempt.
 *
 * [NotFound] and [Failed] are separate because they are not the same statement: the first
 * says the catalogue has no such track and is worth remembering, the second says only that
 * this call did not get an answer and must not be remembered against the song.
 */
sealed interface ProviderResult {
    data class Found(val lyrics: ProviderLyrics) : ProviderResult
    data object NotFound : ProviderResult
    data class Failed(val reason: String) : ProviderResult
}

/** One remote catalogue the resolver can ask. Implementations must not throw: failures are
 *  reported as [ProviderResult.Failed] so the resolver can move on to the next one. */
interface LyricsProvider {
    /** Stable identifier — also the `source` recorded with anything it returns. */
    val id: String

    suspend fun fetch(query: LyricsQuery): ProviderResult
}

/**
 * Turns a provider's answer into the app's own [Lyrics].
 *
 * [preferSynced] picks which body wins when both are present: timed lines are what the
 * player highlights against, so it is the default; turned off, the plain text is preferred
 * and the timing is dropped. Either way the parse is allowed to fail softly — if the synced
 * body is unusable (or the preference says plain), the plain body is what lands, because a
 * document with words is always better than none.
 */
fun ProviderLyrics.toLyrics(songId: String, preferSynced: Boolean = true): Lyrics {
    val timed = synced?.let(LrcParser::parse).orEmpty()
    val untimed = plain.toPlainLines()
    val chosen = when {
        preferSynced -> timed.ifEmpty { untimed }
        else -> untimed.ifEmpty { timed }
    }
    return Lyrics(songId = songId, lines = chosen)
}

/** Plain text becomes one [LyricLine] per non-blank line, none of them stamped. */
internal fun String?.toPlainLines(): List<LyricLine> = this
    ?.lineSequence()
    ?.filter { it.isNotBlank() }
    ?.map { LyricLine(timestampMs = LyricLine.NO_TIMESTAMP, text = it.trim()) }
    ?.toList()
    .orEmpty()
