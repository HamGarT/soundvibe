package com.hamgar.soundvibe.data.player

import com.hamgar.soundvibe.domain.model.EqualizerSettings
import com.hamgar.soundvibe.domain.model.PlaybackSpeed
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
import platform.AVFoundation.AVPlayerItemFailedToPlayToEndTimeNotification
import platform.AVFoundation.currentTime
import platform.AVFoundation.pause
import platform.AVFoundation.rate
import platform.AVFoundation.replaceCurrentItemWithPlayerItem
import platform.AVFoundation.setRate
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
    actual var onPlaybackError: ((String) -> Unit)? = null

    private var endOfTrackObserver: NSObjectProtocol? = null
    private var failedObserver: NSObjectProtocol? = null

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

    actual fun replay() {
        seekTo(0)
        player.setRate(speed.multiplier)
        _state.update { it.copy(isPlaying = true) }
    }

    actual fun play(song: Song) {
        val item = AVPlayerItem(mediaUrl(song))
        attachFailureObserver(item)
        player.replaceCurrentItemWithPlayerItem(item)
        // setRate rather than play(): play() is defined as rate = 1.0 and would drop the
        // session's speed on every track change.
        player.setRate(speed.multiplier)
        _state.value = PlaybackState(
            currentSong = song,
            isPlaying = true,
            durationMs = song.durationMs,
            speed = speed,
        )
    }

    actual fun prepare(song: Song, positionMs: Long) {
        val item = AVPlayerItem(mediaUrl(song))
        attachFailureObserver(item)
        // replaceCurrentItemWithPlayerItem leaves an AVPlayer paused unless rate is set, so
        // the item simply loads and waits at the seeked position.
        player.replaceCurrentItemWithPlayerItem(item)
        player.seekToTime(CMTimeMakeWithSeconds(positionMs / 1000.0, 1000))
        _state.value = PlaybackState(
            currentSong = song,
            isPlaying = false,
            positionMs = positionMs,
            durationMs = song.durationMs,
            speed = speed,
        )
    }

    /**
     * The AVPlayer item's URL for [song] — a file URL for a library track, a network URL for
     * an online one (see `isOnline` in the domain model).
     *
     * The distinction exists because `fileURLWithPath` on `https://…` builds a *file* URL
     * pointing at a file literally named `https://…`, which then fails to open with no error
     * the user would ever see. `NSURL(string:)` is the network form, and a nil back from it
     * means the string was not a URL at all — fall back to the file interpretation, which is
     * the only one left, rather than hand AVPlayer a null item.
     */
    private fun mediaUrl(song: Song): NSURL =
        if (song.uri.startsWith("http")) {
            NSURL(string = song.uri) ?: NSURL.fileURLWithPath(song.uri)
        } else {
            NSURL.fileURLWithPath(song.uri)
        }

    actual fun togglePlayPause() {
        if (player.rate == 0f) {
            player.setRate(speed.multiplier)
            _state.update { it.copy(isPlaying = true) }
        } else {
            player.pause()
            _state.update { it.copy(isPlaying = false) }
        }
    }

    actual fun pause() {
        player.pause()
        _state.update { it.copy(isPlaying = false) }
    }

    /**
     * On `AVPlayer` the rate *is* the transport: 0 means paused, and any other value means
     * playing at that multiple. So this stores the speed and only pushes it at the player when
     * something is actually running — assigning it to a paused player would start playback,
     * turning a tap on the speed control into a tap on play.
     *
     * [play] and [togglePlayPause] apply it on the way in for the same reason: `play()` sets
     * the rate to 1.0 by definition, so the stored speed has to be re-asserted after it.
     */
    actual fun setSpeed(speed: PlaybackSpeed) {
        this.speed = speed
        if (player.rate != 0f) player.setRate(speed.multiplier)
        _state.update { it.copy(speed = speed) }
    }

    private var speed = PlaybackSpeed.NORMAL

    actual fun seekTo(positionMs: Long) {
        player.seekToTime(CMTimeMakeWithSeconds(positionMs / 1000.0, 1000))
        _state.update { it.copy(positionMs = positionMs) }
    }

    /**
     * Accepted and ignored, because there is nowhere here to apply it.
     *
     * `AVPlayer` plays a file; it has no filter stage, and no way to reach the samples on
     * their way out. Making it real means rebuilding this class on `AVAudioEngine`, whose
     * graph can host an `AVAudioUnitEQ` — or, better, a tap running the same
     * [EqualizerEngine] the Android sink does, so both platforms share one set of bands
     * instead of drifting apart.
     *
     * A no-op rather than an exception on purpose: the equaliser screen is a preference the
     * user is free to set on either platform, and it is stored either way. What differs is
     * only whether anything is listening to it yet.
     */
    actual fun setEqualizer(settings: EqualizerSettings) = Unit

    actual fun stop() {
        player.pause()
        player.replaceCurrentItemWithPlayerItem(null)
        _state.value = PlaybackState.Idle
    }

    actual fun release() {
        endOfTrackObserver?.let { NSNotificationCenter.defaultCenter.removeObserver(it) }
        endOfTrackObserver = null
        failedObserver?.let { NSNotificationCenter.defaultCenter.removeObserver(it) }
        failedObserver = null
    }

    private fun attachFailureObserver(item: AVPlayerItem) {
        failedObserver?.let { NSNotificationCenter.defaultCenter.removeObserver(it) }
        failedObserver = NSNotificationCenter.defaultCenter.addObserverForName(
            AVPlayerItemFailedToPlayToEndTimeNotification,
            item,
            NSOperationQueue.mainQueue,
        ) { _ ->
            _state.update { it.copy(isPlaying = false) }
            onPlaybackError?.invoke(item.error?.localizedDescription ?: "Playback failed")
        }
    }

    /** The AVPlayer item is left alone on purpose — see the expect declaration. */
    actual fun refreshMetadata(song: Song) {
        _state.update { current ->
            if (current.currentSong?.id == song.id) current.copy(currentSong = song) else current
        }
    }
}
