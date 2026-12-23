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
     * The platform's own id for the album this file belongs to — MediaStore's `ALBUM_ID` on
     * Android, null on iOS, where files are read one at a time and there is no album table.
     *
     * Carried as the fallback for grouping files that carry no album tag at all: on Android the
     * id follows where the files sit as well as what they say, so a folder of untitled rips
     * still comes out as one record instead of dissolving into "Unknown album". See
     * [com.hamgar.soundvibe.domain.usecase.library.ObserveAlbumsUseCase].
     */
    val albumId: String? = null,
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
    /**
     * When the file's bytes last changed, epoch millis. `0` means unknown.
     *
     * Carried for one job: it is what makes the cover cache notice an edit. Artwork is keyed
     * on the song's URI, which is exactly what does *not* change when the picture inside the
     * file is replaced, so without a version alongside it the image loader goes on serving
     * the previous cover from its cache. See [SongArtwork].
     */
    val modifiedAtMs: Long = 0L,
    /** Client identity required by some online stream hosts for this one resolved URL. */
    val streamUserAgent: String? = null,
)
