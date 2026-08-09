package com.hamgar.soundvibe.data.mediasource

import com.hamgar.soundvibe.domain.model.Song
import platform.Foundation.NSFileManager

/**
 * No consent step here: the scanner only ever walks the app's own sandbox, so anything it
 * found is the app's to remove.
 */
actual class MediaFileDeleter {
    actual suspend fun delete(song: Song): Boolean =
        NSFileManager.defaultManager.removeItemAtPath(song.uri, null)
}
