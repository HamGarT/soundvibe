package com.hamgar.soundvibe.domain.repository

import com.hamgar.soundvibe.domain.model.Song
import kotlinx.coroutines.flow.StateFlow

interface MusicLibraryRepository {
    /** Songs currently known to the library. Empty until the first [scan] completes. */
    val songs: StateFlow<List<Song>>

    /** Re-reads the device's audio files and replaces [songs]. */
    suspend fun scan()
}
