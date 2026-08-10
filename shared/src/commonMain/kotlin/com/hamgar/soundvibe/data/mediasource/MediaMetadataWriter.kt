package com.hamgar.soundvibe.data.mediasource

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
     * Applies [title], [artist] and [album] to [song].
     *
     * Returns [MetadataWriteResult.Success] carrying nothing meaningful — the repository builds
     * the updated [Song] — or one of the failure cases, each of which the editor renders
     * differently. Never throws: a platform API refusing a column is an expected outcome here,
     * not an exceptional one.
     */
    suspend fun write(song: Song, title: String, artist: String, album: String): MetadataWriteResult
}
