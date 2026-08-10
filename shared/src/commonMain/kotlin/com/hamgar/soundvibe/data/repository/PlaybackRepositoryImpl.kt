package com.hamgar.soundvibe.data.repository

import com.hamgar.soundvibe.core.common.currentTimeMillis
import com.hamgar.soundvibe.data.player.AudioPlayer
import com.hamgar.soundvibe.data.player.QueueManager
import com.hamgar.soundvibe.domain.model.PlaybackState
import com.hamgar.soundvibe.domain.model.Queue
import com.hamgar.soundvibe.domain.model.RepeatMode
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.repository.ListeningStatsRepository
import com.hamgar.soundvibe.domain.repository.PlaybackRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class PlaybackRepositoryImpl(
    private val audioPlayer: AudioPlayer,
    private val queueManager: QueueManager,
    private val listeningStats: ListeningStatsRepository,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) : PlaybackRepository {

    override val playbackState: StateFlow<PlaybackState> = audioPlayer.state
    override val queue: StateFlow<Queue> = queueManager.queue

    init {
        // Auto-advance. The player knows a track finished but nothing about what follows it;
        // the queue knows the order but not when to move. This is the seam between them.
        //
        // Routing it through [skipNext] rather than a special end-of-track path is what makes
        // repeat work: QueueManager.next() returns the *same* index under RepeatMode.ONE, the
        // next one under OFF, and wraps under ALL. One rule, and the end of a track behaves
        // exactly like pressing next.
        audioPlayer.onTrackEnded = { skipNext() }
    }

    override fun play(song: Song) {
        queueManager.set(listOf(song), 0)
        start(song)
    }

    override fun playQueue(songs: List<Song>, startIndex: Int) {
        queueManager.set(songs, startIndex)?.let(::start)
    }

    override fun restore(
        songs: List<Song>,
        startIndex: Int,
        positionMs: Long,
        shuffle: Boolean,
        repeatMode: RepeatMode,
    ) {
        val song = queueManager.set(songs, startIndex) ?: return
        queueManager.setShuffle(shuffle)
        queueManager.setRepeatMode(repeatMode)
        // prepare, not start: a restore loads the track paused and must not count as a play.
        audioPlayer.prepare(song, positionMs)
    }

    override fun togglePlayPause() = audioPlayer.togglePlayPause()
    override fun seekTo(positionMs: Long) = audioPlayer.seekTo(positionMs)
    override fun skipNext() { queueManager.next()?.let(::start) }
    override fun skipPrevious() { queueManager.previous()?.let(::start) }
    override fun skipToIndex(index: Int) { queueManager.jumpTo(index)?.let(::start) }
    override fun setShuffle(enabled: Boolean) = queueManager.setShuffle(enabled)
    override fun setRepeatMode(mode: RepeatMode) = queueManager.setRepeatMode(mode)
    override fun stop() = audioPlayer.stop()

    override fun refreshSongMetadata(song: Song) {
        queueManager.replaceSong(song)
        audioPlayer.refreshMetadata(song)
    }

    /**
     * The single point at which a track actually begins, and therefore the only place a play
     * is counted.
     *
     * Counting here rather than at the call sites is what makes the figure mean "listens"
     * instead of "taps". Every route in — a tap, auto-advance, a repeat replaying the same
     * track, skipping forward or back — arrives here and counts once. Equally, the skips
     * above only reach it when the queue actually yielded a track, so pressing next at the
     * end of a queue with repeat off counts nothing, because nothing plays.
     */
    private fun start(song: Song) {
        audioPlayer.play(song)
        scope.launch { listeningStats.recordPlay(song.id, currentTimeMillis()) }
    }
}
