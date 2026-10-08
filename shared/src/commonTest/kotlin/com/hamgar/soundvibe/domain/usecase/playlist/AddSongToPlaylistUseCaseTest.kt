package com.hamgar.soundvibe.domain.usecase.playlist

import com.hamgar.soundvibe.domain.model.AudioFormat
import com.hamgar.soundvibe.domain.model.Playlist
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.model.isOnline
import com.hamgar.soundvibe.domain.model.onlineSong
import com.hamgar.soundvibe.domain.model.videoId
import com.hamgar.soundvibe.domain.repository.OnlineTrackRepository
import com.hamgar.soundvibe.domain.repository.PlaylistRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The contract that turns "add to playlist" into a lasting record of an internet track.
 *
 * Everything under test here is the *identity* decision: which song counts as online (the
 * `yt:` marker and nothing else — a YouTube Music platform id can be any alphanumeric string,
 * so the prefix is the only test that holds), and what the disk gets as a result. A local
 * file needs nothing — its row is already findable through the library — while an online
 * result has no library behind it and is only as durable as the snapshot this use case writes.
 */
class AddSongToPlaylistUseCaseTest {

    private val local = Song(
        id = "42",
        uri = "content://media/external/audio/media/42",
        title = "A local file",
        artist = "Somebody",
        album = "Somewhere",
        durationMs = 1_000L,
        format = AudioFormat.MP3,
        sizeBytes = 16_000L,
    )

    @Test
    fun `an online song is snapshot before its id enters the crate`() = runTest {
        val online = onlineSong(videoId = "dQw4w9WgXcQ", title = "Get Lucky", artist = "Daft Punk")
        val snapshots = mutableListOf<Song>()
        val playlists = FakePlaylistRepository(
            onAddSong = { playlistId, songId ->
                // The moment the id is stored the record must already exist, so a crash in
                // between can never leave a crate pointing at a track nothing can describe.
                assertTrue(
                    snapshots.any { it.id == songId },
                    "addSong($playlistId, $songId) ran before the online snapshot was saved",
                )
            },
        )
        val onlineTracks = FakeOnlineTrackRepository(onSave = snapshots::add)
        val useCase = AddSongToPlaylistUseCase(playlists, onlineTracks)

        val result = useCase("cr1", online)

        assertEquals(AddToPlaylistResult.Added, result)
        assertTrue(online.isOnline)
        assertEquals(Link("cr1", online.id), Link.of(playlists.addedSongs.single()))
        // The snapshot is a full self-describing row — the screen it came from is gone, so
        // the copy must be able to answer for it.
        assertEquals("dQw4w9WgXcQ", online.videoId)
        assertEquals(online, snapshots.single())
    }

    @Test
    fun `a local song is added without touching the online store`() = runTest {
        assertFalse(local.isOnline)
        val playlists = FakePlaylistRepository()
        val onlineTracks = FakeOnlineTrackRepository()

        val result = AddSongToPlaylistUseCase(playlists, onlineTracks)("cr1", local)

        assertEquals(AddToPlaylistResult.Added, result)
        assertEquals(Link("cr1", "42"), Link.of(playlists.addedSongs.single()))
        assertTrue(onlineTracks.saved.isEmpty(), "a local file must not be snapshotted")
    }

    @Test
    fun `an already present song is rejected without rewriting anything`() = runTest {
        val online = onlineSong(videoId = "dQw4w9WgXcQ", title = "Get Lucky", artist = "Daft Punk")
        val playlists = FakePlaylistRepository(
            initial = listOf(Playlist(id = "cr1", name = "Daft", songIds = listOf(online.id))),
        )
        val onlineTracks = FakeOnlineTrackRepository()

        val result = AddSongToPlaylistUseCase(playlists, onlineTracks)("cr1", online)

        assertEquals(AddToPlaylistResult.AlreadyPresent, result)
        assertTrue(playlists.addedSongs.isEmpty())
        assertTrue(onlineTracks.saved.isEmpty())
    }

    private class FakePlaylistRepository(
        initial: List<Playlist> = emptyList(),
        private val onAddSong: (playlistId: String, songId: String) -> Unit = { _, _ -> },
    ) : PlaylistRepository {
        override val playlists: StateFlow<List<Playlist>> = MutableStateFlow(initial)
        val addedSongs = mutableListOf<Pair<String, String>>()

        override suspend fun createPlaylist(name: String): Playlist =
            Playlist(id = "p-$name".hashCode().toString(), name = name, songIds = emptyList())

        override suspend fun renamePlaylist(playlistId: String, name: String) = Unit
        override suspend fun deletePlaylist(playlistId: String) = Unit
        override suspend fun addSong(playlistId: String, songId: String) {
            onAddSong(playlistId, songId)
            addedSongs += playlistId to songId
        }
        override suspend fun removeSong(playlistId: String, songId: String) = Unit
        override suspend fun reorderSongs(playlistId: String, songIds: List<String>) = Unit
    }

    private class FakeOnlineTrackRepository(
        private val onSave: (Song) -> Unit = {},
    ) : OnlineTrackRepository {
        private val _tracks = MutableStateFlow<List<Song>>(emptyList())
        override val tracks: StateFlow<List<Song>> = _tracks
        val saved = mutableListOf<Song>()

        override suspend fun save(song: Song) {
            onSave(song)
            saved += song
            _tracks.value = _tracks.value + song
        }
    }

    private data class Link(val playlistId: String, val songId: String) {
        companion object {
            fun of(pair: Pair<String, String>) = Link(pair.first, pair.second)
        }
    }
}