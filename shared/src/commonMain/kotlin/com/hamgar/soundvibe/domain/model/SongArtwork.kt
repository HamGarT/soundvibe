package com.hamgar.soundvibe.domain.model

/**
 * Where a song's cover art can be found, in preference order.
 *
 * Two sources, because neither alone is enough. [albumArtUri] is MediaStore's album-art table,
 * which is keyed on the album tag: a file whose tags carry no album — most things a downloader
 * produces — has no row there and comes back empty however good the picture inside the file is.
 * [songUri] is the file itself, whose embedded cover is per-track and needs no album at all,
 * but which is missing on plenty of well-tagged library music that only has album art.
 *
 * Resolved by the platform's image loader, which reads the file first and falls back to the
 * album. See `withPlatformArtwork` in `core.designsystem.image`.
 */
data class SongArtwork(
    val songUri: String,
    val albumArtUri: String? = null,
    /**
     * The file's modification time, which turns the cache key into "this file as it is now".
     *
     * The URI alone identifies the *file*, and that is what the loader would otherwise cache
     * on — so replacing the cover inside it would leave every screen showing the old picture
     * until something happened to evict it.
     */
    val version: Long = 0L,
)

/**
 * This song's cover art locator, for [com.hamgar.soundvibe.core.designsystem.component.ArtworkImage].
 *
 * Deliberately not the raw [Song.albumArtUri]: that one stays as it is, the album-art URI and
 * nothing else, because the media session hands it straight to the platform player for the
 * notification and lock screen, where it has to be a plain image URI.
 *
 * Online songs are resolved differently — see [isOnline]: there is no file to read a picture
 * out of, and their [Song.uri] is a `ytmusic:` marker rather than anything fetchable, so the
 * thumbnail URL *is* the artwork and goes in [SongArtwork.songUri]. The platform loader's
 * http branch is the one that knows how to fetch it.
 */
val Song.artwork: SongArtwork
    get() = if (isOnline) {
        SongArtwork(songUri = albumArtUri ?: uri, version = modifiedAtMs)
    } else {
        SongArtwork(songUri = uri, albumArtUri = albumArtUri, version = modifiedAtMs)
    }
