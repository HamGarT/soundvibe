package com.hamgar.soundvibe.data.mediasource

import com.hamgar.soundvibe.domain.model.Song
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSFileManager

/**
 * No consent step here: the scanner only ever walks the app's own sandbox, so anything it
 * found is the app's to remove.
 *
 * Which also means the batch is genuinely per file rather than all-or-nothing, unlike the
 * Android path — each removal can fail on its own and only the ones that went are reported.
 */
actual class MediaFileDeleter {
    // The null is the NSError** out-parameter, which is an interop pointer type. Passing the
    // error along would mean allocating a pointer to inspect a message nothing here reads —
    // a false return already says the file is still there, which is all the caller acts on.
    @OptIn(ExperimentalForeignApi::class)
    actual suspend fun delete(songs: List<Song>): List<Song> = songs.filter { song ->
        NSFileManager.defaultManager.removeItemAtPath(song.uri, null)
    }
}
