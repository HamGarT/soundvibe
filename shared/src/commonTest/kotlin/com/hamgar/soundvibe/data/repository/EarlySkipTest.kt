package com.hamgar.soundvibe.data.repository

import com.hamgar.soundvibe.domain.model.AudioFormat
import com.hamgar.soundvibe.domain.model.PlaybackState
import com.hamgar.soundvibe.domain.model.Song
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class EarlySkipTest {
    private val song = Song("id", "uri", "Title", "", "", 100_000L, AudioFormat.MP3, 0)

    @Test
    fun requiresLessThanThirtyPercentAndTheQueuedSong() {
        val state = PlaybackState(song, positionMs = 29_999, durationMs = 100_000)
        assertEquals(song, state.earlySkippedSong(song.id))
        assertNull(state.copy(positionMs = 30_000).earlySkippedSong(song.id))
        assertNull(state.earlySkippedSong("pending-track"))
        assertNull(state.copy(currentSong = null).earlySkippedSong(song.id))
    }

    @Test
    fun usesTrackDurationWhenPlayerHasNoneAndIgnoresUnknownDuration() {
        val state = PlaybackState(song, positionMs = 10_000)
        assertEquals(song, state.earlySkippedSong(song.id))
        assertNull(state.copy(currentSong = song.copy(durationMs = 0)).earlySkippedSong(song.id))
    }
}
