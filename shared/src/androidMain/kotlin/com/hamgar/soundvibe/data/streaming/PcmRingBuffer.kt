package com.hamgar.soundvibe.data.streaming

/**
 * Fixed-capacity FIFO of PCM bytes, handing decoded audio from the playback thread to the
 * streaming thread.
 *
 * The two sides run at different rhythms and neither can wait for the other. ExoPlayer
 * delivers audio in bursts, whenever the decoder happens to produce a frame; WebRTC asks for
 * exactly one 10 ms slice every 10 ms and stalls its audio device if it does not get one.
 * This buffer is what absorbs that mismatch.
 *
 * Overflow and underrun are both normal here, not errors, and each resolves in the direction
 * that keeps a live stream live:
 *
 * - **Overflow** — the stream stalled but playback did not — drops the *oldest* bytes.
 *   Keeping them would trade a permanently growing delay for audio the listener no longer
 *   cares about. This is a broadcast, not a download.
 * - **Underrun** — playback is paused, or the decoder fell behind — pads with silence.
 *   Returning short would stall WebRTC's audio thread, which is far worse than a gap.
 *
 * Every member is safe to call from either thread.
 */
internal class PcmRingBuffer(val capacityBytes: Int) {

    init {
        require(capacityBytes > 0) { "capacityBytes debe ser > 0, llego $capacityBytes" }
    }

    private val bytes = ByteArray(capacityBytes)
    private val lock = Any()

    private var readIndex = 0
    private var stored = 0
    private var dropped = 0L
    private var padded = 0L

    /** Bytes currently queued and readable. */
    val available: Int get() = synchronized(lock) { stored }

    /**
     * Bytes discarded on overflow since construction. Steadily climbing means the stream is
     * not draining as fast as playback fills it, which is worth surfacing — it is heard as
     * chopped audio on the listening end.
     */
    val droppedBytes: Long get() = synchronized(lock) { dropped }

    /** Bytes of silence handed out on underrun since construction. */
    val silenceBytes: Long get() = synchronized(lock) { padded }

    fun write(source: ByteArray, offset: Int, length: Int) {
        if (length <= 0) return
        synchronized(lock) {
            var srcOffset = offset
            var srcLength = length

            // A single write larger than the whole buffer can only end with its tail resident,
            // so the head is dropped up front rather than copied and immediately overwritten.
            if (srcLength > capacityBytes) {
                val skipped = srcLength - capacityBytes
                srcOffset += skipped
                srcLength = capacityBytes
                dropped += skipped
            }

            val overflow = stored + srcLength - capacityBytes
            if (overflow > 0) {
                readIndex = (readIndex + overflow) % capacityBytes
                stored -= overflow
                dropped += overflow
            }

            val writeIndex = (readIndex + stored) % capacityBytes
            val firstChunk = minOf(srcLength, capacityBytes - writeIndex)
            source.copyInto(bytes, writeIndex, srcOffset, srcOffset + firstChunk)
            if (firstChunk < srcLength) {
                source.copyInto(bytes, 0, srcOffset + firstChunk, srcOffset + srcLength)
            }
            stored += srcLength
        }
    }

    /**
     * Fills [length] bytes of [destination], padding with silence when the queue runs dry.
     *
     * @return how many of those bytes were real audio. The remainder, if any, is silence —
     *   the caller always gets a full [length] bytes written.
     */
    fun read(destination: ByteArray, offset: Int, length: Int): Int {
        if (length <= 0) return 0
        synchronized(lock) {
            val readable = minOf(length, stored)
            if (readable > 0) {
                val firstChunk = minOf(readable, capacityBytes - readIndex)
                bytes.copyInto(destination, offset, readIndex, readIndex + firstChunk)
                if (firstChunk < readable) {
                    bytes.copyInto(destination, offset + firstChunk, 0, readable - firstChunk)
                }
                readIndex = (readIndex + readable) % capacityBytes
                stored -= readable
            }
            if (readable < length) {
                destination.fill(0, offset + readable, offset + length)
                padded += (length - readable)
            }
            return readable
        }
    }

    /**
     * Drops everything queued.
     *
     * Called on a format change or when a listener joins: the bytes in flight belong to the
     * previous track or to a moment already gone, and playing them out first would put the
     * listener behind the host for the rest of the session.
     */
    fun clear() {
        synchronized(lock) {
            readIndex = 0
            stored = 0
        }
    }
}
