package com.hamgar.soundvibe.data.mediasource

import com.hamgar.soundvibe.domain.model.Song

/**
 * Removes tracks' files from the device.
 *
 * Platform-specific for the same reason [MediaFileScanner] is, and then some: on Android the
 * app does not own files it did not create, so from API 30 the delete has to be routed through
 * a system consent dialog rather than performed directly. That needs an Activity, which is why
 * the Android actual is built in `MainActivity` alongside `PermissionController` instead of
 * coming from the shared DI graph.
 */
expect class MediaFileDeleter {
    /**
     * Deletes every song in [songs], returning the ones actually removed.
     *
     * **Takes a list rather than a single song deliberately.** Android's `createDeleteRequest`
     * accepts a batch and raises exactly one consent dialog for it, so deleting a selection of
     * twenty tracks by calling a single-song delete twenty times would put twenty dialogs in
     * front of the user. A single delete is this with a list of one — see
     * [com.hamgar.soundvibe.domain.repository.MusicLibraryRepository.delete].
     *
     * An empty result covers both refusal and failure; the caller's response is the same
     * either way, which is to leave the library alone.
     */
    suspend fun delete(songs: List<Song>): List<Song>
}
