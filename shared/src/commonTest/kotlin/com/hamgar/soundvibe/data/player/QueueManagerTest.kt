package com.hamgar.soundvibe.data.player

import com.hamgar.soundvibe.domain.model.AudioFormat
import com.hamgar.soundvibe.domain.model.RepeatMode
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.model.isOnline
import com.hamgar.soundvibe.domain.model.onlineSong
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The queue's side of a playlist that mixes files and internet results.
 *
 * Playing a crate that holds both is the whole reason online tracks can be filed into crates
 * at all, so the failure modes here are: order (the queue must walk the list exactly as the
 * crate lists it, no partitioning of the kinds), identity (each online entry must survive the
 * walk still carrying its `yt:` id and its marker uri, which is what the session recorder and
 * the player re-key on), and a clean end rather than an invented step.
 */
class QueueManagerTest {

    private val local1 = Song(
        id = "1",
        uri = "content://media/external/audio/media/1",
        title = "Local one",
        artist = "Someone",
        album = "Place",
        durationMs = 100_000L,
        format = AudioFormat.MP3,
        sizeBytes = 32_000L,
    )
    private val local2 = Song(
        id = "2",
        uri = "content://media/external/audio/media/2",
        title = "Local two",
        artist = "Someone",
        album = "Place",
        durationMs = 110_000L,
        format = AudioFormat.MP3,
        sizeBytes = 33_000L,
    )
    private val online1 = onlineSong(videoId = "aaa111", title = "Online one", artist = "Daft Punk")
    private val online2 = onlineSong(videoId = "bbb222", title = "Online two", artist = "Daft Punk")

    @Test
    fun `a mixed crate queue is walked in crate order with identities intact`() {
        val crateOrder = listOf(local1, online1, local2, online2)
        val queue = QueueManager()

        val first = queue.set(crateOrder, startIndex = 0)

        assertEquals(local1, first)
        assertEquals(crateOrder.map { it.id }, queue.queue.value.items.map { it.id })

        val second = queue.next()
        assertEquals(online1, second)
        assertTrue(second!!.isOnline)
        assertEquals("yt:aaa111", second.id)
        assertEquals("ytmusic:aaa111", second.uri)

        val third = queue.next()
        assertEquals(local2, third)
        assertTrue(!third!!.isOnline)

        val fourth = queue.next()
        assertEquals(online2, fourth)
        assertTrue(fourth!!.isOnline)

        // Repeat is off, so the run ends rather than wrapping — the last entry is the last.
        assertNull(queue.next())
    }

    @Test
    fun `previous walks back across the kinds to the local start`() {
        val queue = QueueManager()
        queue.set(listOf(local1, online1, local2, online2), startIndex = 3)
        assertEquals(RepeatMode.OFF, queue.queue.value.repeatMode)
        assertEquals(online2, queue.queue.value.items[queue.queue.value.currentIndex])

        assertEquals(local2, queue.previous())
        assertEquals(online1, queue.previous())
        assertEquals(local1, queue.previous())
        assertNull(queue.previous())
    }

    @Test
    fun `jumpTo lands on whichever kind the chosen index holds`() {
        val queue = QueueManager()
        queue.set(listOf(local1, online1, local2, online2), startIndex = 0)

        val landed = queue.jumpTo(1)

        assertEquals(online1, landed)
        assertTrue(landed!!.isOnline)
        assertEquals(1, queue.queue.value.currentIndex)
    }

    @Test
    fun `insertNext slots the song right after the current one and makes it current`() {
        val queue = QueueManager()
        queue.set(listOf(local1, online1, local2, online2), startIndex = 0)

        val started = queue.insertNext(online2)

        assertEquals(online2, started)
        val state = queue.queue.value
        assertEquals(listOf(local1, online2, online1, local2, online2).map { it.id }, state.items.map { it.id })
        assertEquals(1, state.currentIndex)
        // The song that was next before is pushed one slot later — pressing next later
        // continues from it, not from the start.
        assertEquals(online1, queue.next())
    }

    @Test
    fun `insertNext into an empty queue starts the walk at that one song`() {
        val queue = QueueManager()

        val started = queue.insertNext(local2)

        assertEquals(local2, started)
        assertEquals(listOf(local2), queue.queue.value.items)
        assertEquals(0, queue.queue.value.currentIndex)
        assertNull(queue.next())
    }

    @Test
    fun `add appends without moving the current track`() {
        val queue = QueueManager()
        queue.set(listOf(local1, online1), startIndex = 0)

        val result = queue.add(online2)

        assertNull(result) // something was already playing, so nothing tells the caller to start
        val state = queue.queue.value
        assertEquals(listOf(local1, online1, online2).map { it.id }, state.items.map { it.id })
        assertEquals(0, state.currentIndex)
    }

    @Test
    fun `add to an empty queue returns the song so the caller can start it`() {
        val queue = QueueManager()

        val result = queue.add(local1)

        assertEquals(local1, result)
        assertEquals(listOf(local1), queue.queue.value.items)
        assertEquals(0, queue.queue.value.currentIndex)
    }
}