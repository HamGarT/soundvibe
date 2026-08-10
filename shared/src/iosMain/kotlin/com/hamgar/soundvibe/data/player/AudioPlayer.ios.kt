package com.hamgar.soundvibe.data.player

import com.hamgar.soundvibe.domain.model.PlaybackState
import com.hamgar.soundvibe.domain.model.Song
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import platform.AVFoundation.AVPlayer
import platform.AVFoundation.AVPlayerItem
import platform.AVFoundation.AVPlayerItemDidPlayToEndTimeNotification
import platform.AVFoundation.currentTime
import platform.AVFoundation.pause
import platform.AVFoundation.play
import platform.AVFoundation.rate
import platform.AVFoundation.replaceCurrentItemWithPlayerItem
import platform.AVFoundation.seekToTime
import platform.CoreMedia.CMTimeGetSeconds
import platform.CoreMedia.CMTimeMakeWithSeconds
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.Foundation.NSURL
import platform.darwin.NSObjectProtocol

/**
 * Wraps a single AVPlayer instance. Background playback additionally requires the
 * "audio" UIBackgroundMode (see Info.plist) and an AVAudioSession configured for
 * playback — see AudioSessionBridge.swift in iosApp for the session activation, which
 * must happen from the app target, not this framework.
 */
@OptIn(ExperimentalForeignApi::class)
actual class AudioPlayer {

    private val player = AVPlayer()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private val _state = MutableStateFlow(PlaybackState.Idle)
    actual val state: StateFlow<PlaybackState> = _state.asStateFlow()

    actual var onTrackEnded: (() -> Unit)? = null

    private var endOfTrackObserver: NSObjectProtocol? = null

    init {
        endOfTrackObserver = NSNotificationCenter.defaultCenter.addObserverForName(
            AVPlayerItemDidPlayToEndTimeNotification,
            null,
            NSOperationQueue.mainQueue,
        ) { _ ->
            _state.update { it.copy(isPlaying = false) }
            onTrackEnded?.invoke()
        }
        scope.launch {
            while (true) {
                if (player.rate != 0f) {
                    val seconds = CMTimeGetSeconds(player.currentTime())
                    _state.update { it.copy(positionMs = (seconds * 1000).toLong()) }
                }
                delay(500)
            }
        }
    }

    actual fun play(song: Song) {
        val url = NSURL.fileURLWithPath(song.uri)
        val item = AVPlayerItem(url)
        player.replaceCurrentItemWithPlayerItem(item)
        player.play()
        _state.value = PlaybackState(currentSong = song, isPlaying = true, durationMs = song.durationMs)
    }

    actual fun prepare(song: Song, positionMs: Long) {
        val url = NSURL.fileURLWithPath(song.uri)
        val item = AVPlayerItem(url)
        // replaceCurrentItemWithPlayerItem leaves an AVPlayer paused unless rate is set, so
        // the item simply loads and waits at the seeked position.
        player.replaceCurrentItemWithPlayerItem(item)
        player.seekToTime(CMTimeMakeWithSeconds(positionMs / 1000.0, 1000))
        _state.value = PlaybackState(
            currentSong = song,
            isPlaying = false,
            positionMs = positionMs,
            durationMs = song.durationMs,
        )
    }

    actual fun togglePlayPause() {
        if (player.rate == 0f) {
            player.play()
            _state.update { it.copy(isPlaying = true) }
        } else {
            player.pause()
            _state.update { it.copy(isPlaying = false) }
        }
    }

    actual fun seekTo(positionMs: Long) {
        player.seekToTime(CMTimeMakeWithSeconds(positionMs / 1000.0, 1000))
        _state.update { it.copy(positionMs = positionMs) }
    }

    actual fun stop() {
        player.pause()
        player.replaceCurrentItemWithPlayerItem(null)
        _state.value = PlaybackState.Idle
    }

    actual fun release() {
        endOfTrackObserver?.let { NSNotificationCenter.defaultCenter.removeObserver(it) }
        endOfTrackObserver = null
    }

    /** The AVPlayer item is left alone on purpose — see the expect declaration. */
    actual fun refreshMetadata(song: Song) {
        _state.update { current ->
            if (current.currentSong?.id == song.id) current.copy(currentSong = song) else current
        }
    }
}
