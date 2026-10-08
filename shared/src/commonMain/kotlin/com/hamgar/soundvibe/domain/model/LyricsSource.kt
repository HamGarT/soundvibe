package com.hamgar.soundvibe.domain.model

/**
 * Where a set of lyrics came from — the two catalogues the app can fetch from, plus the
 * document's own history.
 *
 * Stored with the document rather than inferred on read, because once the user has edited a
 * fetched set the origin is the only remaining record of it, and the label in the Lyrics tab
 * is read straight from this string.
 *
 * The ids are persisted, so they are never renamed: a rename would show old documents under
 * an unknown source. `null` in [Lyrics.source] means fetched before sources were recorded,
 * or written by an older build.
 */
object LyricsSource {
    /** The community catalogue at lrclib.net — open, read-only, keyed by title and artist. */
    const val LRCLIB = "lrclib"

    /** SimpMusic's own catalogue at api-lyrics.simpmusic.org — keyed by YouTube video id. */
    const val SIMPMUSIC = "simpmusic"
}
