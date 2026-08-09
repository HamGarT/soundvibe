package com.hamgar.soundvibe.domain.model

/**
 * Where playback was left, as of the last time it was recorded.
 *
 * Holds song *ids* rather than [Song]s: a session outlives the process, and the library it
 * refers to is rescanned on every launch. Resolving the ids at restore time is what keeps a
 * track deleted from the device in the meantime from resurrecting as a phantom queue entry.
 */
data class PlaybackSession(
    val songIds: List<String>,
    val currentIndex: Int,
    val positionMs: Long,
    val shuffle: Boolean,
    val repeatMode: RepeatMode,
) {
    val currentSongId: String? get() = songIds.getOrNull(currentIndex)
}
