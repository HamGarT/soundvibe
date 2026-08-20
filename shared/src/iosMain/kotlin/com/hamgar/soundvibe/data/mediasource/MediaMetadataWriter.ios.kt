package com.hamgar.soundvibe.data.mediasource

import com.hamgar.soundvibe.domain.model.AlbumWriteResult
import com.hamgar.soundvibe.domain.model.MetadataWriteResult
import com.hamgar.soundvibe.domain.model.Song

/**
 * **Not implemented on iOS yet.**
 *
 * There is no MediaStore here to update. `MediaFileScanner.ios` reads tags out of the file
 * itself through AVFoundation, and AVFoundation has no in-place tag writer: changing a tag
 * means running the asset through an `AVAssetExportSession` with new metadata and swapping the
 * result over the original, which is a re-mux of the whole file rather than a field update.
 */
actual class MediaMetadataWriter {
    actual suspend fun write(
        song: Song,
        title: String,
        artist: String,
        album: String,
        cover: ByteArray?,
    ): MetadataWriteResult = MetadataWriteResult.Unsupported

    actual suspend fun writeAlbumInfo(
        songs: List<Song>,
        album: String?,
        cover: ByteArray?,
    ): AlbumWriteResult = AlbumWriteResult.Unsupported
}
