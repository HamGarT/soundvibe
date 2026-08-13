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
)

/**
 * A stand-in for whatever a friend is broadcasting.
 *
 * The server reports *that* someone is live, not what they are playing — carrying titles needs
 * the presence layer that would let a host announce them. Until then a friend who is live has
 * to have some track attached, because that is what marks them online.
 */
fun liveNowPlayingSong(): Song = Song(
    id = "live",
    uri = "",
    title = "Live now",
    artist = "",
    album = "",
    durationMs = 0,
    format = AudioFormat.OTHER,
    sizeBytes = 0,
)
