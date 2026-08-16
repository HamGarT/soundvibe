package com.hamgar.soundvibe.domain.model

/**
 * A single audio file discovered on the device. [uri] is an opaque, platform-specific
 * locator (content:// on Android, a file path on iOS) that only [com.hamgar.soundvibe.data.player.AudioPlayer]
 * and [com.hamgar.soundvibe.data.mediasource.MediaFileScanner] are allowed to interpret.
 */
data class Song(
    val id: String,
    val uri: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val format: AudioFormat,
    val sizeBytes: Long,
    val bitrateKbps: Int? = null,
    val trackNumber: Int? = null,
    val albumArtUri: String? = null,
    /**
     * When the file appeared on the device, epoch millis. `0` means unknown — sorting newest
     * first therefore drops unknowns to the bottom, which is where they belong.
     *
     * Not when the track was *released* or last played: it is the file's arrival time
     * (MediaStore's `DATE_ADDED` on Android, the file's creation date on iOS).
     */
    val dateAddedEpochMs: Long = 0L,
    /**
     * True when the file looks like a voice message or a recording rather than music — see
     * [com.hamgar.soundvibe.data.mediasource.VoiceNoteDetector].
     *
     * Carried on every song rather than filtered away during the scan, so the preference that
     * hides them can be turned on and off without re-reading the device. It is also the honest
     * shape: the file *is* on the device, and the library is choosing not to show it.
     */
    val isVoiceNote: Boolean = false,
)
