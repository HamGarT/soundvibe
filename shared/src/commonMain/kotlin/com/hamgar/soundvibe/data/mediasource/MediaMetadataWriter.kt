package com.hamgar.soundvibe.data.mediasource

import com.hamgar.soundvibe.domain.model.AlbumWriteResult
import com.hamgar.soundvibe.domain.model.MetadataWriteResult
import com.hamgar.soundvibe.domain.model.Song

/**
 * Writes a track's tags back to wherever the platform reads them from.
 *
 * Platform-specific for the same reasons [MediaFileDeleter] is — on Android editing media the
 * app does not own needs a system consent dialog from API 30, which needs an Activity, so the
 * Android actual is built in `MainActivity` rather than in the shared DI graph.
 */
expect class MediaMetadataWriter {
    /**
     * Applies [title], [artist] and [album] to [song], and [cover] as its artwork when one is
     * given — null leaves whatever picture the file already carries alone, which is not the
     * same as removing it.
     *
     * Returns [MetadataWriteResult.Success] carrying the updated [Song], or one of the failure
     * cases, each of which the editor renders differently. Never throws: a platform API
     * refusing a column is an expected outcome here, not an exceptional one.
     */
    suspend fun write(
        song: Song,
        title: String,
        artist: String,
        album: String,
        cover: ByteArray? = null,
    ): MetadataWriteResult

    /**
     * Applies an album name and/or a cover to every track of an album.
     *
     * Exists as its own entry point rather than as a loop over [write] because of the consent
     * dialog: Android grants write access for a *set* of items in one prompt, so asking once
     * for the whole album is the difference between one dialog and twelve. Each track is then
     * tagged individually, and one that fails does not stop the rest — see
     * [AlbumWriteResult.Partial].
     *
     * A null argument leaves that part of the tag as it is.
     */
    suspend fun writeAlbumInfo(
        songs: List<Song>,
        album: String?,
        cover: ByteArray?,
    ): AlbumWriteResult
}
