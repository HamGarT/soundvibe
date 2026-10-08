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
 * [album] is the release the response named, and it names one only on collection pages —
 * a shelf row links the album it sits on, a search result does not (see
 * [com.hamgar.soundvibe.data.remote.onlinemusic.YtMusicApi.Track.album]). So it is blank
 * exactly when the platform did not say, which the player shows as no album line rather
 * than as an invented one — a guessed album name would read as fact in the queue and in the
 * media notification alike.
 *
 * The thumbnail is the standard YouTube still for the video id: it exists for every upload
 * and is large enough for the full-screen surfaces that read [Song.albumArtUri] (the
 * turntable, the media session). The response's own row thumbnails ride alongside on
 * [OnlineSearchRow] rather than replacing this one — they come at 60–544px, pre-cropped for
 * a list box, which is the opposite of what a full-screen surface wants.
 */
fun onlineSong(
    videoId: String,
    title: String,
    artist: String,
    album: String = "",
): Song = Song(
    id = ONLINE_SONG_ID_PREFIX + videoId,
    uri = ONLINE_SONG_URI_PREFIX + videoId,
    title = title,
    artist = artist,
    album = album,
    durationMs = 0L,
    // The real container is only known once the stream is resolved — YouTube serves AAC in
    // mp4 or Opus in webm depending on the upload.
    format = AudioFormat.OTHER,
    sizeBytes = 0L,
    albumArtUri = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg",
)
