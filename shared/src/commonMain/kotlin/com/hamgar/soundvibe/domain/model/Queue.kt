package com.hamgar.soundvibe.domain.model

enum class RepeatMode { OFF, ALL, ONE }

data class Queue(
    val items: List<Song> = emptyList(),
    val currentIndex: Int = -1,
    val shuffle: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
) {
    val currentSong: Song? get() = items.getOrNull(currentIndex)
    val hasNext: Boolean get() = repeatMode != RepeatMode.OFF || currentIndex < items.lastIndex
    val hasPrevious: Boolean get() = repeatMode != RepeatMode.OFF || currentIndex > 0

    companion object {
        val Empty = Queue()
    }
}
