package com.hamgar.soundvibe.domain.repository

import com.hamgar.soundvibe.domain.model.PlaybackState
import com.hamgar.soundvibe.domain.model.Queue
import com.hamgar.soundvibe.domain.model.RepeatMode
import com.hamgar.soundvibe.domain.model.Song
import kotlinx.coroutines.flow.StateFlow

interface PlaybackRepository {
    val playbackState: StateFlow<PlaybackState>
    val queue: StateFlow<Queue>

    /** Plays [song] alone, replacing the current queue with just this one track. */
    fun play(song: Song)

    /** Replaces the queue with [songs] and starts playback at [startIndex]. */
    fun playQueue(songs: List<Song>, startIndex: Int = 0)

    fun togglePlayPause()
    fun seekTo(positionMs: Long)
    fun skipNext()
    fun skipPrevious()
    fun skipToIndex(index: Int)
    fun setShuffle(enabled: Boolean)
    fun setRepeatMode(mode: RepeatMode)
    fun stop()
}
