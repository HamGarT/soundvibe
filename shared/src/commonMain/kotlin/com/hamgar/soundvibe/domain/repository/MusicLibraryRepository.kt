package com.hamgar.soundvibe.domain.repository

import com.hamgar.soundvibe.domain.model.Song
import kotlinx.coroutines.flow.StateFlow

interface MusicLibraryRepository {
    /** Songs currently known to the library. Empty until the first [scan] completes. */
    val songs: StateFlow<List<Song>>

    /** Re-reads the device's audio files and replaces [songs]. */
    suspend fun scan()

    /**
     * Removes [song]'s file from the device and drops it from [songs].
     *
     * Returns false if it is still there — on Android the user is asked first and can decline.
     * The library is only updated on success, so a refusal leaves everything as it was.
     */
    suspend fun delete(song: Song): Boolean
}
