package com.hamgar.soundvibe.data.mediasource

import com.hamgar.soundvibe.domain.model.Song

/**
 * Removes a track's file from the device.
 *
 * Platform-specific for the same reason [MediaFileScanner] is, and then some: on Android the
 * app does not own files it did not create, so from API 30 the delete has to be routed through
 * a system consent dialog rather than performed directly. That needs an Activity, which is why
 * the Android actual is built in `MainActivity` alongside `PermissionController` instead of
 * coming from the shared DI graph.
 */
expect class MediaFileDeleter {
    /**
     * Returns true if the file is gone.
     *
     * False covers both refusal and failure — the caller's response is the same either way,
     * which is to leave the library alone.
     */
    suspend fun delete(song: Song): Boolean
}
