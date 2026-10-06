package com.hamgar.soundvibe.domain.model

/**
 * The markers that tell an internet result apart from a file on the device.
 *
 * Online tracks never enter the library: they are search results, played straight from
 * [com.hamgar.soundvibe.domain.repository.OnlineMusicRepository] and gone again when the
 * screen is. But everything downstream — the queue, the session recorder, the stats, the
 * player — understands one shape, [Song], so an online track *is* a Song rather than a
 * parallel type, and these two prefixes are how the pieces that care can tell.
 *
 * [id] carries the platform's own video id under [ONLINE_SONG_ID_PREFIX]: stable forever, and
 * what every lookup keys on. [uri] deliberately carries [ONLINE_SONG_URI_PREFIX] rather than a
 * URL — a YouTube stream address expires after a few hours, so a Song snapshot holding one
 * would go stale within an afternoon. The real URL is fetched at play time instead, see
 * [com.hamgar.soundvibe.domain.repository.OnlineMusicRepository.resolveStream].
 */
const val ONLINE_SONG_ID_PREFIX = "yt:"
const val ONLINE_SONG_URI_PREFIX = "ytmusic:"

/** True when this song is an internet result rather than a file on the device. */
val Song.isOnline: Boolean
    get() = id.startsWith(ONLINE_SONG_ID_PREFIX)

/**
 * The platform video id behind an online song's [Song.id], or null for a local file.
 *
 * The only sanctioned way to un-prefix an id: every request the data layer sends needs the
 * bare video id, and parsing it back here keeps that rule in one place.
 */
val Song.videoId: String?
    get() = if (isOnline) id.removePrefix(ONLINE_SONG_ID_PREFIX) else null

/**
 * Builds the online [Song] for a YouTube Music video.
 *
 * The single construction point for online songs, so the id/uri markers can never drift
 * apart. Everything the search screen shows is known here; everything that needs a network
 * round trip — duration, bitrate, the stream URL — arrives later through
 * [com.hamgar.soundvibe.domain.repository.OnlineMusicRepository.resolveStream].
 *
 * The thumbnail is the standard YouTube still for the video id rather than the URL the search
 * response happens to carry: those come at 60–120px, while `hqdefault` is large enough for
 * the player's artwork and exists for every upload.
 */
fun onlineSong(videoId: String, title: String, artist: String): Song = Song(
    id = ONLINE_SONG_ID_PREFIX + videoId,
    uri = ONLINE_SONG_URI_PREFIX + videoId,
    title = title,
    artist = artist,
    // No album: a search result is one track, and inventing an album name out of the channel
    // would show up as one in the library-shaped rows. Screens for online results show the
    // artist instead.
    album = "",
    durationMs = 0L,
    // The real container is only known once the stream is resolved — YouTube serves AAC in
    // mp4 or Opus in webm depending on the upload.
    format = AudioFormat.OTHER,
    sizeBytes = 0L,
    albumArtUri = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg",
)
