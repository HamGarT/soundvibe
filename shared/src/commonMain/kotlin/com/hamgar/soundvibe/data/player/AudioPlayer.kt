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

    /**
     * Called when the current track reaches its end.
     *
     * A settable hook rather than a flow because there is exactly one consumer —
     * [com.hamgar.soundvibe.data.repository.PlaybackRepositoryImpl], which turns it into the
     * queue's next track. Without it nothing advances on its own and `RepeatMode` never
     * actually repeats.
     */
    var onTrackEnded: (() -> Unit)?

    fun play(song: Song)

    /**
     * Loads [song] seeked to [positionMs] but **paused**, for restoring a session on launch.
     *
     * Distinct from [play] followed by [seekTo] and a pause: that sequence starts the engine
     * and audibly leaks a fraction of a second of the track before the pause lands.
     */
    fun prepare(song: Song, positionMs: Long)

    fun togglePlayPause()
    fun seekTo(positionMs: Long)
    fun stop()
    fun release()
}
