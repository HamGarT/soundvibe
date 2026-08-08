package com.hamgar.soundvibe.feature.songs

import com.hamgar.soundvibe.domain.model.AudioFormat
import com.hamgar.soundvibe.domain.model.Song

/**
 * Declaration order is the order the sort label cycles through, so it matches the
 * TITLE / SIZE / ADDED reading in the design.
 *
 * [ADDED] means newest first — it is the default, since the tracks someone just put on the
 * device are the ones they are looking for.
 */
enum class SongSortOrder { TITLE, SIZE, ADDED }

data class SongsUiState(
    val songs: List<Song> = emptyList(),
    val isLoading: Boolean = false,
    val isRescanning: Boolean = false,
    val permissionDenied: Boolean = false,
    val formatFilter: AudioFormat? = null,
    val sortOrder: SongSortOrder = SongSortOrder.ADDED,
) {
    val storageUsedBytes: Long get() = songs.sumOf { it.sizeBytes }
}
