package com.hamgar.soundvibe.data.repository

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import com.hamgar.soundvibe.core.common.currentTimeMillis
import com.hamgar.soundvibe.data.local.database.OnlineTrack
import com.hamgar.soundvibe.data.local.database.OnlineTrackQueries
import com.hamgar.soundvibe.domain.model.AudioFormat
import com.hamgar.soundvibe.domain.model.ONLINE_SONG_URI_PREFIX
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.model.videoId
import com.hamgar.soundvibe.domain.repository.OnlineTrackRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext

/**
 * [OnlineTrackRepository] over SQLite.
 *
 * The same shape as [PlaylistRepositoryImpl], and for the same reason: [tracks] is a
 * [StateFlow] whose first value is read synchronously during construction, because a crate
 * that holds an online track is often opened during the first composition of a screen and an
 * asynchronous first emission would flash the "not on this device" state before the snapshot
 * arrived.
 */
class OnlineTrackRepositoryImpl(
    private val queries: OnlineTrackQueries,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) : OnlineTrackRepository {

    override val tracks: StateFlow<List<Song>> =
        queries.selectAll()
            .asFlow()
            .mapToList(Dispatchers.Default)
            .map { rows -> rows.map(OnlineTrack::toSong) }
            .stateIn(scope, SharingStarted.Eagerly, loadNow())

    override suspend fun save(song: Song): Unit = withContext(Dispatchers.Default) {
        // Local files are already on the device; writing them here would duplicate the
        // library's job and go stale the moment the file is retagged.
        val videoId = song.videoId ?: return@withContext
        queries.insert(
            id = song.id,
            videoId = videoId,
            title = song.title,
            artist = song.artist,
            album = song.album,
            durationMs = song.durationMs,
            artUri = song.albumArtUri,
            addedAtEpochMs = currentTimeMillis(),
        )
    }

    private fun loadNow(): List<Song> = queries.selectAll().executeAsList().map(OnlineTrack::toSong)
}

/**
 * A stored snapshot back into the one shape every consumer understands.
 *
 * The uri is rebuilt from the `ytmusic:` marker rather than stored: it is the marker the
 * player tests for when deciding a track needs its stream resolved, not a value with any
 * meaning of its own.
 */
private fun OnlineTrack.toSong(): Song = Song(
    id = id,
    uri = ONLINE_SONG_URI_PREFIX + videoId,
    title = title,
    artist = artist,
    album = album,
    durationMs = durationMs,
    // The real container only arrives with the stream; as a snapshot it is unknown.
    format = AudioFormat.OTHER,
    sizeBytes = 0L,
    albumArtUri = artUri,
)
