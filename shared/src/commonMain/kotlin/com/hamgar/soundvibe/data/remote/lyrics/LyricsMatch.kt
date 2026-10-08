package com.hamgar.soundvibe.data.remote.lyrics

import kotlin.math.abs
import kotlin.time.TimeSource

/**
 * How far a candidate may be from the playing track and still be the same recording.
 *
 * Two seconds, the same tolerance [com.hamgar.soundvibe.data.repository.LyricsRepositoryImpl]
 * uses for its fingerprint — one track's worth of rounding between MediaStore and a lyrics
 * index, and far less than the gap between any two songs that also share a title and an
 * artist. The duration is always the *file's*, which is why a record carrying nonsense (the
 * live LRCLIB index has rows stamped 4 seconds for a 230-second song) is rejected rather
 * than trusted.
 *
 * `query.durationMs <= 0` disables the check: with no file duration there is nothing to
 * compare against, and refusing every candidate would be worse than accepting one.
 */
private const val DURATION_TOLERANCE_MS = 2_000L

/** Whether a candidate record describes the recording in [query].
 *
 *  Title and artist must both match once normalised (accent, case and punctuation folded,
 *  containment accepted either way so "Song" finds "Song (Live)"); duration only has to be
 *  close. An empty artist in the query — files genuinely lack one — skips that half rather
 *  than failing everything.
 */
internal fun candidateMatches(
    query: LyricsQuery,
    title: String,
    artist: String,
    durationMs: Long?,
): Boolean = durationMatches(query, durationMs) && titleMatches(query.title, title) &&
    artistMatches(query.artist, artist)

internal fun titleMatches(expected: String, actual: String): Boolean =
    textMatches(expected, actual)

/** The candidate's distance from the playing track's duration, or null when unmeasurable. */
internal fun durationDistance(query: LyricsQuery, durationMs: Long?): Long? = when {
    durationMs == null || query.durationMs <= 0L -> null
    else -> abs(durationMs - query.durationMs)
}

/** Whether a record's own duration still fits the file's — used to re-check a provider's
 *  answer even when the provider was given the duration to search with. */
internal fun durationMatches(query: LyricsQuery, durationMs: Long?): Boolean =
    durationDistance(query, durationMs)?.let { it <= DURATION_TOLERANCE_MS } ?: true

internal fun artistMatches(expected: String, actual: String): Boolean =
    expected.isBlank() || textMatches(expected, actual)

private fun textMatches(expected: String, actual: String): Boolean {
    val want = normalize(expected)
    val got = normalize(actual)
    if (want.isEmpty() || got.isEmpty()) return false
    return want == got || want.contains(got) || got.contains(want)
}

/**
 * Folds a piece of metadata down to comparable letters and digits: lower-cased, accents
 * mapped away (no `java.text.Normalizer` in common code, and the app has exactly two targets
 * to cover), `&` read as "and", hyphens and slashes as the spaces they stand for, every other
 * punctuation mark dropped without leaving a gap — so `Don't` and `Dont` are the same word,
 * and `Song-Name` and `Song Name` are too.
 */
internal fun normalize(value: String): String = buildString(value.length) {
    for (ch in value.lowercase()) {
        val folded = DIACRITICS[ch] ?: ch
        when {
            folded == '&' -> append(" and ")
            folded == '-' || folded == '/' || folded == '–' || folded == '—' -> append(' ')
            folded.isLetterOrDigit() -> append(folded)
            folded == ' ' -> append(' ')
            // Anything else — quotes, brackets, punctuation — is dropped outright.
        }
    }
}.trim().replace(WHITESPACE, " ")

private val WHITESPACE = Regex("""\s+""")

/** Char by Char rather than a decompose step, because this has to compile for Kotlin/Native too. */
private val DIACRITICS: Map<Char, Char> = buildMap {
    fun fold(chars: String, into: Char) = chars.forEach { put(it, into) }
    fold("àáâäãåāăąæ", 'a')
    fold("çćĉċ", 'c')
    fold("ďđ", 'd')
    fold("èéêëēĕėęě", 'e')
    fold("ĝğģ", 'g')
    fold("ĥħ", 'h')
    fold("ìíîïĩīĭįı", 'i')
    fold("ĵ", 'j')
    fold("ķ", 'k')
    fold("ĺļľł", 'l')
    fold("ñńņňŋ", 'n')
    fold("òóôöõøōŏőœ", 'o')
    fold("ŕŗř", 'r')
    fold("śŝşš", 's')
    fold("ţťŧ", 't')
    fold("ùúûüũūŭůűų", 'u')
    fold("ŵ", 'w')
    fold("ýÿŷ", 'y')
    fold("źżž", 'z')
    fold("þ", 't')
    put('ß', 's')
    put('ð', 'd')
}
