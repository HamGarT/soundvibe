package com.hamgar.soundvibe.data.player

import com.hamgar.soundvibe.domain.model.Queue
import com.hamgar.soundvibe.domain.model.RepeatMode
import com.hamgar.soundvibe.domain.model.Song
import kotlin.random.Random
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Pure order/shuffle/repeat bookkeeping for the play queue. Owns no platform types —
 * [com.hamgar.soundvibe.data.repository.PlaybackRepositoryImpl] is the only caller,
 * translating the [Song] each move returns into an [AudioPlayer.play] call.
 *
 * Shuffle is a random walk (no repeat-avoidance history) rather than a fixed shuffled
 * order — good enough until this needs to survive process death.
 */
class QueueManager {

    private val _queue = MutableStateFlow(Queue.Empty)
    val queue: StateFlow<Queue> = _queue.asStateFlow()

    fun set(songs: List<Song>, startIndex: Int): Song? {
        if (songs.isEmpty()) {
            _queue.value = _queue.value.copy(items = emptyList(), currentIndex = -1)
            return null
        }
        val index = startIndex.coerceIn(songs.indices)
        _queue.value = _queue.value.copy(items = songs, currentIndex = index)
        return songs[index]
    }

    fun next(): Song? = move { current ->
        when {
            current.repeatMode == RepeatMode.ONE -> current.currentIndex
            current.shuffle -> current.items.indices.random(Random)
            current.currentIndex < current.items.lastIndex -> current.currentIndex + 1
            current.repeatMode == RepeatMode.ALL -> 0
            else -> null
        }
    }

    fun previous(): Song? = move { current ->
        when {
            current.repeatMode == RepeatMode.ONE -> current.currentIndex
            current.shuffle -> current.items.indices.random(Random)
            current.currentIndex > 0 -> current.currentIndex - 1
            current.repeatMode == RepeatMode.ALL -> current.items.lastIndex
            else -> null
        }
    }

    fun jumpTo(index: Int): Song? = move { current ->
        index.takeIf { it in current.items.indices }
    }

    /**
     * Puts [song] immediately after the current track and makes it current, so the caller can
     * start it. An empty queue becomes a one-track queue. This is "play next": the inserted
     * song is what is now next, and whatever was there is pushed one slot later.
     */
    fun insertNext(song: Song): Song {
        val current = _queue.value
        if (current.items.isEmpty()) {
            _queue.value = current.copy(items = listOf(song), currentIndex = 0)
            return song
        }
        val at = (current.currentIndex + 1).coerceIn(0, current.items.size)
        val items = current.items.toMutableList().apply { add(at, song) }
        _queue.value = current.copy(items = items, currentIndex = at)
        return song
    }

    /**
     * Appends [song] to the end of the queue without moving the current track.
     *
     * Returns [song] when the queue was empty — there is nothing to leave playing, so the
     * caller starts it — and null when it joined an existing queue and playback should be
     * undisturbed.
     */
    fun add(song: Song): Song? {
        val current = _queue.value
        if (current.items.isEmpty()) {
            _queue.value = current.copy(items = listOf(song), currentIndex = 0)
            return song
        }
        _queue.value = current.copy(items = current.items + song)
        return null
    }

    /**
     * Swaps in a re-tagged [song] wherever it appears, leaving the order and position alone.
     *
     * The queue holds whole [Song] values rather than ids, so an edit made elsewhere in the app
     * does not reach it — the queue sheet would go on showing the old title until the queue was
     * rebuilt. Matching on id and replacing in place is what keeps it current without
     * disturbing what is playing.
     */
    fun replaceSong(song: Song) {
        val current = _queue.value
        if (current.items.none { it.id == song.id }) return
        _queue.value = current.copy(
            items = current.items.map { if (it.id == song.id) song else it },
        )
    }

    fun setShuffle(enabled: Boolean) {
        _queue.value = _queue.value.copy(shuffle = enabled)
    }

    fun setRepeatMode(mode: RepeatMode) {
        _queue.value = _queue.value.copy(repeatMode = mode)
    }

    private inline fun move(nextIndex: (Queue) -> Int?): Song? {
        val current = _queue.value
        if (current.items.isEmpty()) return null
        val index = nextIndex(current) ?: return null
        _queue.value = current.copy(currentIndex = index)
        return current.items[index]
    }
}
