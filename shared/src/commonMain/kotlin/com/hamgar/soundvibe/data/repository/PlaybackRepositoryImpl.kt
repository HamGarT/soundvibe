package com.hamgar.soundvibe.data.repository

import com.hamgar.soundvibe.data.player.AudioPlayer
import com.hamgar.soundvibe.data.player.QueueManager
import com.hamgar.soundvibe.domain.model.PlaybackState
import com.hamgar.soundvibe.domain.model.Queue
import com.hamgar.soundvibe.domain.model.RepeatMode
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.repository.PlaybackRepository
import kotlinx.coroutines.flow.StateFlow

class PlaybackRepositoryImpl(
    private val audioPlayer: AudioPlayer,
    private val queueManager: QueueManager,
) : PlaybackRepository {

    override val playbackState: StateFlow<PlaybackState> = audioPlayer.state
    override val queue: StateFlow<Queue> = queueManager.queue

    override fun play(song: Song) {
        queueManager.set(listOf(song), 0)
        audioPlayer.play(song)
    }

    override fun playQueue(songs: List<Song>, startIndex: Int) {
        queueManager.set(songs, startIndex)?.let(audioPlayer::play)
    }

    override fun togglePlayPause() = audioPlayer.togglePlayPause()
    override fun seekTo(positionMs: Long) = audioPlayer.seekTo(positionMs)
    override fun skipNext() { queueManager.next()?.let(audioPlayer::play) }
    override fun skipPrevious() { queueManager.previous()?.let(audioPlayer::play) }
    override fun skipToIndex(index: Int) { queueManager.jumpTo(index)?.let(audioPlayer::play) }
    override fun setShuffle(enabled: Boolean) = queueManager.setShuffle(enabled)
    override fun setRepeatMode(mode: RepeatMode) = queueManager.setRepeatMode(mode)
    override fun stop() = audioPlayer.stop()
}
