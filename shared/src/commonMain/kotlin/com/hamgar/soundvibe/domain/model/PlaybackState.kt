package com.hamgar.soundvibe.domain.model

data class PlaybackState(
    val currentSong: Song? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    /**
     * Reported by the engine rather than held by a screen, because it outlives every screen:
     * the speed set on the player is still in force when the user comes back to it from Home.
     * It deliberately does **not** survive the process — a session that started at 2x
     * tomorrow morning because of a podcast last night would be a surprise, not a preference.
     */
    val speed: PlaybackSpeed = PlaybackSpeed.NORMAL,
) {
    companion object {
        val Idle = PlaybackState()
    }
}
