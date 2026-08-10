package com.hamgar.soundvibe.data.mediasource

import com.hamgar.soundvibe.domain.model.Song

/**
 * Enumerates audio files already stored on the device. Never touches the network.
 * Android reads the MediaStore index; iOS reads the app's on-device document storage
 * (see the actual for how users get files onto the device).
 */
expect class MediaFileScanner {
    suspend fun scan(): List<Song>
}

/**
 * Average bitrate in kbps, worked out from the file's own size and length.
 *
 * The fallback for when the platform will not report one — MediaStore only carries `BITRATE`
 * from API 29. Bytes×8 over milliseconds already *is* kbps, so there is no scale factor here
 * to get wrong.
 *
 * It reads a few percent high on a tagged file, since the cover art and tags are part of the
 * size but not of the audio, and for a VBR file it is the true average rather than the
 * nominal setting. Both are the right answer for a line that is describing the file.
 *
 * Null when there is nothing to divide — a zero-length or zero-byte file — so the caller
 * shows nothing rather than "0 kbps".
 */
internal fun averageBitrateKbps(sizeBytes: Long, durationMs: Long): Int? =
    if (sizeBytes <= 0L || durationMs <= 0L) null else (sizeBytes * 8 / durationMs).toInt()
