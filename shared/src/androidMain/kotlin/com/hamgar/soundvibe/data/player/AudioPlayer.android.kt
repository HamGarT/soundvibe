package com.hamgar.soundvibe.data.player

import android.content.Context
import androidx.core.net.toUri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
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
 * Wraps a single ExoPlayer instance.
 *
 * The player is deliberately owned here rather than by the service: every screen already
 * drives it directly, and `PlaybackService` in `androidApp` attaches a `MediaSession` to this
 * same instance through [mediaPlayer]. That keeps the session a *view onto* playback instead
 * of a second source of truth the UI would have to round-trip through.
 */
actual class AudioPlayer(context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val exoPlayer = ExoPlayer.Builder(context)
        // handleAudioFocus lets the system duck or pause this player for calls, alarms and
        // other apps — required for anything that keeps playing outside the foreground.
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .build(),
            /* handleAudioFocus = */ true,
        )
        .build()

    private val _state = MutableStateFlow(PlaybackState.Idle)
    actual val state: StateFlow<PlaybackState> = _state.asStateFlow()

    actual var onTrackEnded: (() -> Unit)? = null

    /**
     * The underlying Media3 player, for `androidApp`'s `PlaybackService` to build its
     * `MediaSession` over. Android-only by nature, so it has no place on the `expect`
     * declaration; nothing in `commonMain` can see it.
     */
    val mediaPlayer: Player get() = exoPlayer

    init {
        exoPlayer.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _state.update { it.copy(isPlaying = isPlaying) }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                when (playbackState) {
                    Player.STATE_READY ->
                        _state.update { it.copy(durationMs = exoPlayer.duration.coerceAtLeast(0)) }
                    Player.STATE_ENDED -> onTrackEnded?.invoke()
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
        exoPlayer.setMediaItem(song.toMediaItem())
        exoPlayer.prepare()
        exoPlayer.play()
        _state.value = PlaybackState(currentSong = song, isPlaying = true, durationMs = song.durationMs)
    }

    actual fun prepare(song: Song, positionMs: Long) {
        // playWhenReady is set explicitly: a previous play() leaves it true, and the player
        // would start the moment it finished buffering.
        exoPlayer.playWhenReady = false
        exoPlayer.setMediaItem(song.toMediaItem())
        exoPlayer.prepare()
        exoPlayer.seekTo(positionMs)
        _state.value = PlaybackState(
            currentSong = song,
            isPlaying = false,
            positionMs = positionMs,
            durationMs = song.durationMs,
        )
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

    /**
     * The ExoPlayer media item is left alone on purpose — see the expect declaration. One
     * visible consequence: the media notification and lock-screen controls keep the old title
     * until the next track starts, because Media3 reads those from the session's current
     * `MediaItem`, not from this flow.
     */
    actual fun refreshMetadata(song: Song) {
        _state.update { current ->
            if (current.currentSong?.id == song.id) current.copy(currentSong = song) else current
        }
    }
}

/**
 * Carries the track's metadata into the player.
 *
 * Not decoration: the media notification and the lock-screen controls are drawn by the system
 * from whatever `MediaMetadata` the session's current item holds. A bare `MediaItem.fromUri`
 * plays fine but shows up as an untitled, artless notification.
 */
private fun Song.toMediaItem(): MediaItem = MediaItem.Builder()
    .setUri(uri)
    .setMediaId(id)
    .setMediaMetadata(
        MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .setArtworkUri(albumArtUri?.toUri())
            .setIsBrowsable(false)
            .setIsPlayable(true)
            .build(),
    )
    .build()
