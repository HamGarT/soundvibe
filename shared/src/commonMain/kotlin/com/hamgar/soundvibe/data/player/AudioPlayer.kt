package com.hamgar.soundvibe.data.player

import com.hamgar.soundvibe.domain.model.PlaybackState
import com.hamgar.soundvibe.domain.model.Song
import kotlinx.coroutines.flow.StateFlow

/**
 * Thin wrapper over the platform playback engine (Media3 ExoPlayer on Android, AVPlayer
 * on iOS). A single instance is owned by the DI graph and shared by every screen that
 * needs playback state (mini player, now playing, queue).
 */
expect class AudioPlayer {
    val state: StateFlow<PlaybackState>

    fun play(song: Song)
    fun togglePlayPause()
    fun seekTo(positionMs: Long)
    fun stop()
    fun release()
}
