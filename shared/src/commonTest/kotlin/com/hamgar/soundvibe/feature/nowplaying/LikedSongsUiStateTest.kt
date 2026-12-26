package com.hamgar.soundvibe.feature.nowplaying

import com.hamgar.soundvibe.domain.model.AudioFormat
import com.hamgar.soundvibe.domain.model.LIKED_SONGS_ID
import com.hamgar.soundvibe.domain.model.PlaybackState
import com.hamgar.soundvibe.domain.model.Playlist
import com.hamgar.soundvibe.domain.model.Song
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LikedSongsUiStateTest {
    @Test
    fun `liked membership follows the playing song without changing crate membership`() {
        val song = Song("one", "file", "One", "Artist", "Album", 60_000L, AudioFormat.MP3, 1L)
        val state = NowPlayingUiState(
            playback = PlaybackState(currentSong = song),
            playlists = listOf(
                Playlist(LIKED_SONGS_ID, "Liked Songs", listOf(song.id)),
                Playlist("crate", "My crate", listOf(song.id)),
            ),
        )

        assertTrue(state.isCurrentSongLiked)
        assertEquals(setOf("crate"), state.playlistIdsContainingSong)
        assertEquals("My crate", state.playlistLabel)
        assertFalse(state.copy(playback = PlaybackState.Idle).isCurrentSongLiked)
    }
}
