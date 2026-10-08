package com.hamgar.soundvibe.data.remote.lyrics

import com.hamgar.soundvibe.domain.model.LyricLine

/**
 * The LRC that both providers hand back as `syncedLyrics`, parsed into lines.
 *
 * The format is a timestamp tag per line — `[mm:ss]`, `[mm:ss.xx]`, `[mm:ss.xxx]` — with the
 * text after it. Two details in the wild matter here:
 *
 * - **A line may carry several tags**, `[00:10.00][00:50.00]chorus`, which is one line sung
 *   twice; it becomes one [LyricLine] per tag, not one line with two times.
 * - **The fraction's digit count varies.** One, two or three digits are all seen; they are
 *   read as a decimal fraction of a second (`0.5` = 500 ms), which coincides with the
 *   centisecond reading for the common two-digit case.
 *
 * Anything else on its own line — `[ar:Artist]`, `[offset:500]`, `[title:...]` — is metadata
 * and carries no text after it, so it drops out naturally. `offset` is deliberately *not*
 * applied: the sign convention disagrees between players, and a fixed wrong shift is worse
 * than none.
 *
 * Results come back sorted by time. Files in the wild are not always in order, and every
 * consumer — the highlight, the editor's stamping — assumes the list ascends.
 */
internal object LrcParser {

    /** `[mm:ss]`, `[mm:ss.xx]`, `[m:ss.xxx]` — minutes may run to three digits. */
    private val TIMESTAMP = Regex("""\[(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?]""")

    /**
     * The document's timed lines, or an empty list when there are none — which is the signal
     * that what was handed over was not actually synced text (a provider that put plain
     * words in the synced field, say) and the caller should fall back to the plain body.
     */
    fun parse(text: String): List<LyricLine> {
        val lines = mutableListOf<LyricLine>()

        for (raw in text.lineSequence()) {
            val line = raw.trim()
            if (line.isEmpty()) continue

            val stamps = TIMESTAMP.findAll(line).toList()
            // No tag on this line: metadata, or untimed words inside a synced body. Either
            // way there is nothing to highlight against, so it goes.
            if (stamps.isEmpty()) continue

            val body = line.substring(stamps.last().range.last + 1).trim()
            if (body.isEmpty()) continue

            for (stamp in stamps) {
                val minutes = stamp.groupValues[1].toLongOrNull() ?: continue
                val seconds = stamp.groupValues[2].toLongOrNull() ?: continue
                val fraction = stamp.groupValues[3]
                lines += LyricLine(
                    timestampMs = minutes * 60_000L + seconds * 1_000L + fraction.toMillis(),
                    text = body,
                )
            }
        }

        return lines.sortedBy { it.timestampMs }
    }

    /**
     * `5` → 500 ms, `55` → 550 ms, `500` → 500 ms: the digits are the fraction of a second,
     * padded on the right rather than the left, so a two-digit centisecond stamp and a
     * three-digit millisecond stamp land on the same value.
     */
    private fun String.toMillis(): Long =
        (padEnd(3, '0').take(3).toLongOrNull() ?: 0L)
}
