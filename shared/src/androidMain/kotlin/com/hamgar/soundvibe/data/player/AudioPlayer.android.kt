package com.hamgar.soundvibe.data.player

import android.content.Context
import androidx.core.net.toUri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.RenderersFactory
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.TeeAudioProcessor
import com.hamgar.soundvibe.core.common.logDebug
import com.hamgar.soundvibe.data.remote.onlinemusic.YOUTUBE_STREAM_USER_AGENT
import com.hamgar.soundvibe.data.streaming.PlayerAudioTap
import com.hamgar.soundvibe.domain.model.EqualizerSettings
import com.hamgar.soundvibe.domain.model.PlaybackSpeed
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

    /**
     * Copies decoded audio out for broadcasting to friends who tune in.
     *
     * Android-only by nature, like [mediaPlayer], so it has no place on the `expect`
     * declaration; nothing in `commonMain` can see it. Idle — and free — until something
     * calls [PlayerAudioTap.startCapturing].
     */
    val audioTap = PlayerAudioTap()

    /**
     * The user's equaliser curve, applied in the sink — see [EqualizerAudioProcessor].
     *
     * Held here rather than built inside the renderers factory because [setEqualizer] has to
     * reach it while a track is playing.
     */
    private val equalizerEngine = EqualizerEngine()

    private val httpDataSourceFactory = DefaultHttpDataSource.Factory()
        .setUserAgent(YOUTUBE_STREAM_USER_AGENT)
        .setDefaultRequestProperties(mapOf("Referer" to "https://www.youtube.com/"))
        .setAllowCrossProtocolRedirects(true)
        .setConnectTimeoutMs(10_000)
        .setReadTimeoutMs(15_000)

    private val exoPlayer = ExoPlayer.Builder(
        context,
        streamingRenderersFactory(context, audioTap, equalizerEngine),
    )
        .setMediaSourceFactory(
            DefaultMediaSourceFactory(context).setDataSourceFactory(
                DefaultDataSource.Factory(
                    context,
                    httpDataSourceFactory,
                ),
            ),
        )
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
    actual var onPlaybackError: ((String) -> Unit)? = null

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

            // Without this the failure only reaches logcat as ExoPlayerImplInternal's raw
            // stack — nothing names it as this player's, or says which track it was.
            override fun onPlayerError(error: PlaybackException) {
                val http = error.httpFailure()
                val detail = http?.let {
                    "HTTP ${it.responseCode} host=${it.dataSpec.uri.host} position=${it.dataSpec.position} length=${it.dataSpec.length} client=${it.dataSpec.uri.getQueryParameter("c")} itag=${it.dataSpec.uri.getQueryParameter("itag")}"
                } ?: error.message.orEmpty()
                android.util.Log.e("AudioPlayer", "player error: ${error.errorCodeName} — $detail")
                _state.update { it.copy(isPlaying = false) }
                onPlaybackError?.invoke(http?.let { "HTTP ${it.responseCode} from ${it.dataSpec.uri.host}" } ?: error.errorCodeName)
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

    /**
     * The rate in force, carried across tracks by hand.
     *
     * ExoPlayer keeps its own playback parameters across media items, so the *engine* needs no
     * help — but [play] and [prepare] rebuild [PlaybackState] from scratch, and without this
     * the reported speed would snap back to 1.0x on every track while the audio kept running
     * fast.
     */
    private var speed = PlaybackSpeed.NORMAL

    actual fun replay() {
        seekTo(0)
        exoPlayer.play()
    }

    actual fun play(song: Song) {
        httpDataSourceFactory.setUserAgent(song.streamUserAgent ?: YOUTUBE_STREAM_USER_AGENT)
        exoPlayer.setMediaItem(song.toMediaItem())
        exoPlayer.prepare()
        exoPlayer.play()
        _state.value = PlaybackState(
            currentSong = song,
            isPlaying = true,
            durationMs = song.durationMs,
            speed = speed,
        )
    }

    actual fun prepare(song: Song, positionMs: Long) {
        httpDataSourceFactory.setUserAgent(song.streamUserAgent ?: YOUTUBE_STREAM_USER_AGENT)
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
            speed = speed,
        )
    }

    actual fun togglePlayPause() {
        if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
    }

    actual fun pause() {
        exoPlayer.pause()
    }

    actual fun setSpeed(speed: PlaybackSpeed) {
        this.speed = speed
        exoPlayer.setPlaybackSpeed(speed.multiplier)
        _state.update { it.copy(speed = speed) }
    }

    actual fun seekTo(positionMs: Long) {
        exoPlayer.seekTo(positionMs)
        _state.update { it.copy(positionMs = positionMs) }
    }

    /**
     * Takes effect on the next buffer, so a slider moved during playback is heard about as
     * fast as it can be — no reconfiguring of the sink, and nothing to restart.
     */
    actual fun setEqualizer(settings: EqualizerSettings) {
        equalizerEngine.update(settings)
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

private fun PlaybackException.httpFailure(): HttpDataSource.InvalidResponseCodeException? =
    generateSequence(cause) { it.cause }
        .filterIsInstance<HttpDataSource.InvalidResponseCodeException>()
        .firstOrNull()

/**
 * Builds the renderers with three extra audio processors spliced in ahead of the speaker.
 *
 * Order matters, and it is the reason this exists rather than a bare `ExoPlayer.Builder`:
 *
 * 1. [SonicAudioProcessor] resamples to [PlayerAudioTap.OUTPUT_SAMPLE_RATE]. Music files are
 *    usually 44.1 kHz and WebRTC runs at 48 kHz; sending 44.1 kHz audio to a 48 kHz pipeline
 *    plays it back sharp and fast. ExoPlayer's own Sonic sits *after* the processors handed
 *    in here, so relying on it would leave the tap reading the original rate.
 * 2. [TeeAudioProcessor] copies the now-48 kHz audio to [tap] and passes it through
 *    unmodified. Being a pass-through is what keeps a fault in the tap from taking the user's
 *    own playback down with it.
 * 3. [EqualizerAudioProcessor] applies the user's curve — **after** the tap, on purpose. An
 *    equaliser is set for the room, the headphones and the ears it is playing into; pushing it
 *    down the wire would impose one listener's correction on everybody who tuned in, and a
 *    +12 dB bass shelf meant for a phone speaker is not a favour to somebody on studio
 *    monitors. Friends hear the track; the owner hears their version of it.
 *
 * The trade-off: the speaker now gets 48 kHz too, whether or not anyone is listening. On
 * Android that is close to free — the audio HAL is typically running at 48 kHz anyway, so
 * this usually replaces a resample rather than adding one.
 *
 * By this point the pipeline has already converted to 16-bit PCM, which is what Sonic
 * requires and what the tap assumes.
 */
private fun streamingRenderersFactory(
    context: Context,
    tap: PlayerAudioTap,
    equalizer: EqualizerEngine,
): RenderersFactory =
    object : DefaultRenderersFactory(context) {
        override fun buildAudioSink(
            context: Context,
            enableFloatOutput: Boolean,
            enableAudioTrackPlaybackParams: Boolean,
        ): AudioSink = DefaultAudioSink.Builder(context)
            .setEnableFloatOutput(enableFloatOutput)
            .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
            .setAudioProcessors(
                arrayOf(
                    SonicAudioProcessor().apply {
                        setOutputSampleRateHz(PlayerAudioTap.OUTPUT_SAMPLE_RATE)
                    },
                    TeeAudioProcessor(tap),
                    EqualizerAudioProcessor(equalizer),
                ),
            )
            .build()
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
