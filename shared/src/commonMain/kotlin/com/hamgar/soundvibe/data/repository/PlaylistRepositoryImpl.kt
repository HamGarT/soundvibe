package com.hamgar.soundvibe.data.repository

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import com.hamgar.soundvibe.data.local.database.PlaylistQueries
import com.hamgar.soundvibe.data.local.database.PreferenceQueries
import com.hamgar.soundvibe.domain.model.Playlist
import com.hamgar.soundvibe.domain.model.LIKED_SONGS_ID
import com.hamgar.soundvibe.domain.repository.PlaylistRepository
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext

/**
 * Marks the seeding as done, so deleting the three crates is respected instead of being undone
 * on the next launch.
 *
 * A preference rather than "is the table empty?", because those are different questions: a
 * user who deleted every crate has an empty table and must not be handed the seeds back.
 */
private const val KEY_PLAYLISTS_SEEDED = "playlists_seeded"

/**
 * The crates every install starts with.
 *
 * Real, empty and editable — not decoration. They exist so a new user's Home is not a blank
 * space, and so there is somewhere obvious to put the first track they want to keep. Home
 * hides them one by one as the user's own crates arrive (see `visibleCrates`), but they stay
 * in the database and in the full playlists list until deleted.
 */
private val SeededCrates = listOf(
    "Late Shift",
    "Soft Static",
    "Side A of Nothing",
)

/**
 * Crates, in the app's database.
 *
 * Replaces an in-memory `MutableStateFlow` seeded from `SampleContent`, which had two
 * problems: nothing a user created survived a restart, and the seeds carried invented song ids
 * so every crate opened onto "none of this crate's tracks are on this device".
 *
 * [playlists] is a [StateFlow] because callers depend on reading a current value
 * synchronously. The first value is loaded on this thread during construction, for the reason
 * `SettingsRepositoryImpl` does the same: Home reads it during its first composition, and an
 * asynchronous first emission would paint an empty crate grid and then snap.
 */
class PlaylistRepositoryImpl(
    private val queries: PlaylistQueries,
    private val preferences: PreferenceQueries,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) : PlaylistRepository {

    init {
        seedIfFirstRun()
        ensureLikedSongs()
    }

    override val playlists: StateFlow<List<Playlist>> =
        // Two queries rather than one join: SQLDelight would hand a join back as one row per
        // song, and a crate with no songs would either vanish or need an outer join with
        // nullable columns to be regrouped anyway. Both tables notify their listeners on
        // write, so `combine` re-emits whichever one changed.
        combine(
            queries.selectPlaylists().asFlow().mapToList(Dispatchers.Default),
            queries.selectSongs().asFlow().mapToList(Dispatchers.Default),
        ) { crates, songs ->
            val byPlaylist = songs.groupBy { it.playlistId }
            crates.map { crate ->
                Playlist(
                    id = crate.id,
                    name = crate.name,
                    songIds = byPlaylist[crate.id].orEmpty().map { it.songId },
                    coverUri = crate.coverUri,
                    isSeeded = crate.isSeeded != 0L,
                )
            }
        }.stateIn(scope, SharingStarted.Eagerly, loadNow())

    override suspend fun createPlaylist(name: String): Playlist = withContext(Dispatchers.Default) {
        val playlist = Playlist(id = Random.nextLong().toString(), name = name)
        queries.insertPlaylist(
            id = playlist.id,
            name = playlist.name,
            coverUri = null,
            sortIndex = queries.nextSortIndex().executeAsOne(),
            isSeeded = 0L,
        )
        playlist
    }

    override suspend fun renamePlaylist(playlistId: String, name: String): Unit =
        withContext(Dispatchers.Default) {
            if (playlistId == LIKED_SONGS_ID) return@withContext
            queries.renamePlaylist(name = name, id = playlistId)
        }

    override suspend fun deletePlaylist(playlistId: String): Unit = withContext(Dispatchers.Default) {
        if (playlistId == LIKED_SONGS_ID) return@withContext
        queries.transaction {
            queries.deleteSongsOf(playlistId)
            queries.deletePlaylist(playlistId)
        }
    }

    override suspend fun addSong(playlistId: String, songId: String): Unit =
        withContext(Dispatchers.Default) {
            queries.transaction {
                if (playlistId == LIKED_SONGS_ID &&
                    queries.selectSongs().executeAsList().any { it.playlistId == playlistId && it.songId == songId }
                ) return@transaction
                queries.insertSong(
                    playlistId = playlistId,
                    songId = songId,
                    position = queries.nextPosition(playlistId).executeAsOne(),
                )
            }
        }

    override suspend fun removeSong(playlistId: String, songId: String): Unit =
        withContext(Dispatchers.Default) {
            queries.deleteOneSong(playlistId, songId)
        }

    override suspend fun reorderSongs(playlistId: String, songIds: List<String>): Unit =
        withContext(Dispatchers.Default) {
            // Rewritten wholesale rather than diffed: a crate holds a handful of tracks, and
            // working out the minimal set of position updates costs more than replacing them.
            queries.transaction {
                queries.deleteSongsOf(playlistId)
                songIds.forEachIndexed { index, songId ->
                    queries.insertSong(playlistId, songId, index.toLong())
                }
            }
        }

    /** The current contents, read synchronously — see the note on [playlists]. */
    private fun loadNow(): List<Playlist> {
        val songs = queries.selectSongs().executeAsList().groupBy { it.playlistId }
        return queries.selectPlaylists().executeAsList().map { crate ->
            Playlist(
                id = crate.id,
                name = crate.name,
                songIds = songs[crate.id].orEmpty().map { it.songId },
                coverUri = crate.coverUri,
                isSeeded = crate.isSeeded != 0L,
            )
        }
    }

    private fun seedIfFirstRun() {
        val alreadySeeded = preferences.selectAll().executeAsList()
            .any { it.key == KEY_PLAYLISTS_SEEDED }
        if (alreadySeeded) return

        queries.transaction {
            SeededCrates.forEachIndexed { index, name ->
                queries.insertPlaylist(
                    // Fixed ids, not random ones: the crate tint on Home and on the detail
                    // hero is chosen by hashing the id, so a seed that got a new id on every
                    // install would be a different colour on every device.
                    id = "seed-${name.lowercase().replace(' ', '-')}",
                    name = name,
                    coverUri = null,
                    sortIndex = index.toLong(),
                    isSeeded = 1L,
                )
            }
        }
        preferences.upsert(KEY_PLAYLISTS_SEEDED, "true")
    }

    private fun ensureLikedSongs() {
        if (queries.selectPlaylists().executeAsList().any { it.id == LIKED_SONGS_ID }) return
        queries.insertPlaylist(
            id = LIKED_SONGS_ID,
            name = "Liked Songs",
            coverUri = null,
            sortIndex = -1L,
            isSeeded = 0L,
        )
    }
}
