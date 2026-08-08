package com.hamgar.soundvibe.domain.model

data class PlaybackState(
    val currentSong: Song? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
) {
    companion object {
        val Idle = PlaybackState()
    }
}
