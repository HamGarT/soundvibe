package com.hamgar.soundvibe.data.player

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.hamgar.soundvibe.domain.model.PlaybackState
import com.hamgar.soundvibe.domain.model.Song
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Wraps a single ExoPlayer instance. There is no MediaSessionService here — playback
 * only survives while the app is foregrounded. Promoting this to a foreground service
 * with a MediaSession is the natural next step (see docs/ARCHITECTURE.md).
 */
actual class AudioPlayer(context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val exoPlayer = ExoPlayer.Builder(context).build()

    private val _state = MutableStateFlow(PlaybackState.Idle)
    actual val state: StateFlow<PlaybackState> = _state.asStateFlow()

    init {
        exoPlayer.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _state.update { it.copy(isPlaying = isPlaying) }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    _state.update { it.copy(durationMs = exoPlayer.duration.coerceAtLeast(0)) }
                }
            }
        })
        scope.launch {
            while (true) {
                if (exoPlayer.isPlaying) {
                    _state.update { it.copy(positionMs = exoPlayer.currentPosition) }
                }
                delay(500)
            }
        }
    }

    actual fun play(song: Song) {
        exoPlayer.setMediaItem(MediaItem.fromUri(song.uri))
        exoPlayer.prepare()
        exoPlayer.play()
        _state.value = PlaybackState(currentSong = song, isPlaying = true, durationMs = song.durationMs)
    }

    actual fun togglePlayPause() {
        if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
    }

    actual fun seekTo(positionMs: Long) {
        exoPlayer.seekTo(positionMs)
        _state.update { it.copy(positionMs = positionMs) }
    }

    actual fun stop() {
        exoPlayer.stop()
        _state.value = PlaybackState.Idle
    }

    actual fun release() {
        exoPlayer.release()
    }
}
