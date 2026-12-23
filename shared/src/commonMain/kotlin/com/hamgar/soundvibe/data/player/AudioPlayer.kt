package com.hamgar.soundvibe.data.player

import com.hamgar.soundvibe.domain.model.EqualizerSettings
import com.hamgar.soundvibe.domain.model.PlaybackSpeed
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

    /**
     * Called when the engine fails to play the current track (bad URL, codec/network error).
     * The repository uses this to surface a notice and skip instead of leaving silent playback.
     */
    var onPlaybackError: ((String) -> Unit)?

    fun play(song: Song)

    fun replay()

    /**
     * Loads [song] seeked to [positionMs] but **paused**, for restoring a session on launch.
     *
     * Distinct from [play] followed by [seekTo] and a pause: that sequence starts the engine
     * and audibly leaks a fraction of a second of the track before the pause lands.
     */
    fun prepare(song: Song, positionMs: Long)

    fun togglePlayPause()

    /**
     * Pauses if anything is playing, and does nothing otherwise.
     *
     * Distinct from [togglePlayPause], which cannot express "stop, whatever state you are in"
     * — the sleep timer firing on an already-paused player would *start* it.
     */
    fun pause()

    fun seekTo(positionMs: Long)

    /**
     * Sets the playback rate, now and for every track that follows in this session.
     *
     * Sticky on purpose: a speed that reset at the end of each track would have to be set
     * again every three minutes, which is not a control anybody wants.
     */
    fun setSpeed(speed: PlaybackSpeed)

    /**
     * Applies the user's equaliser curve to everything the engine plays from here on.
     *
     * Takes the whole [EqualizerSettings] rather than a band at a time so a platform is free to
     * rebuild its filters in one go — the coefficients of a peaking filter depend on the sample
     * rate and the gain together, and six separate calls would rebuild the chain six times for
     * one preset tap.
     *
     * Implemented on Android; a no-op on iOS, whose `AVPlayer` has no filter stage to hang it
     * on. See the iOS actual.
     */
    fun setEqualizer(settings: EqualizerSettings)
    fun stop()
    fun release()

    /**
     * Swaps in new tags for the track already loaded, if it is [song].
     *
     * Deliberately does **not** touch the playback engine. The player holds its own copy of the
     * [Song] purely to report [PlaybackState.currentSong], so editing a track's tags leaves
     * that copy stale while the library has already moved on — which is why an edit used to
     * need an app restart to show up on the player. Reloading the media item would fix the
     * system notification too, but at the cost of interrupting playback to rename the thing
     * currently playing, which is a bad trade.
     *
     * A no-op when a different track is loaded, so a background edit cannot retitle whatever
     * happens to be playing.
     */
    fun refreshMetadata(song: Song)
}
