package com.hamgar.soundvibe.domain.repository

import com.hamgar.soundvibe.domain.model.PlaybackSpeed
import com.hamgar.soundvibe.domain.model.PlaybackState
import com.hamgar.soundvibe.domain.model.Queue
import com.hamgar.soundvibe.domain.model.RepeatMode
import com.hamgar.soundvibe.domain.model.Song
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

interface PlaybackRepository {
    val playbackState: StateFlow<PlaybackState>
    val queue: StateFlow<Queue>

    /** Start time of the loaded play, when known. Pausing and resuming keep the same start time. */
    fun startedAtEpochMs(songId: String): Long? = null

    /**
     * One-shot messages a user should actually see — a track that could not be played, for
     * instance. Collected at the app root and shown as a snackbar, because the failure can
     * happen while any screen is up.
     */
    val notices: Flow<String>

    /** Plays [song] alone, replacing the current queue with just this one track. */
    fun play(song: Song)

    /** Replaces the queue with [songs] and starts playback at [startIndex]. */
    fun playQueue(songs: List<Song>, startIndex: Int = 0)

    /**
     * Puts [song] immediately after whatever is playing now and starts it — "play next".
     *
     * The track takes over the current slot's place in line: pressing next afterwards lands on
     * whatever came after it. An empty queue becomes a queue of this one track.
     */
    fun playNext(song: Song)

    /**
     * Appends [song] to the end of the queue without disturbing what is playing — "add to
     * queue". Starts playback only when nothing was queued.
     */
    fun addToQueue(song: Song)

    /**
     * Restores a queue **paused** at [positionMs], for picking up where the last session left
     * off. Unlike [playQueue] nothing starts playing — a cold start that began blaring audio
     * on its own would be a surprise, so the user presses play.
     */
    fun restore(
        songs: List<Song>,
        startIndex: Int,
        positionMs: Long,
        shuffle: Boolean,
        repeatMode: RepeatMode,
    )

    fun togglePlayPause()
    fun seekTo(positionMs: Long)

    /** Sets the playback rate for this session — see [PlaybackSpeed]. */
    fun setSpeed(speed: PlaybackSpeed)
    fun skipNext(recordSkip: Boolean = true)
    fun skipPrevious()
    fun skipToIndex(index: Int)
    fun setShuffle(enabled: Boolean)
    fun setRepeatMode(mode: RepeatMode)
    fun stop()

    /**
     * Propagates edited tags to the playing track and the queue.
     *
     * Playback state and the queue each hold their own [Song] copies, taken when the track was
     * enqueued — they are not views onto the library. So editing a track's tags updates the
     * library and leaves the player showing the old title until the app is restarted, unless
     * the change is pushed here too.
     *
     * Does not touch the playback engine: nothing about a rename requires reloading the audio.
     */
    fun refreshSongMetadata(song: Song)
}
