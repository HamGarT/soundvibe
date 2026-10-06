package com.hamgar.soundvibe.data.repository

import com.hamgar.soundvibe.data.remote.onlinemusic.YtMusicApi
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.model.onlineSong
import com.hamgar.soundvibe.domain.model.videoId
import com.hamgar.soundvibe.domain.repository.OnlineMusicRepository

/**
 * [OnlineMusicRepository] over [YtMusicApi] — the only translation this feature needs.
 *
 * Deliberately keeps the two moments separate: search builds [Song]s from what YouTube Music
 * already knows, and [resolveStream] fills in what only a player request can. Nothing here
 * stores either answer — no database, no file, no cache beyond Coil's for the artwork — so an
 * online track is exactly as durable as the screen that found it. That is the whole point:
 * `main` is the Play Store build with no internet music, and this branch's feature must leave
 * no residue behind for it to trip over.
 */
class OnlineMusicRepositoryImpl(private val api: YtMusicApi) : OnlineMusicRepository {

    override suspend fun search(query: String): List<Song> =
        api.search(query).map { track ->
            onlineSong(
                videoId = track.videoId,
                title = track.title,
                artist = track.artist,
            )
        }

    override suspend fun resolveStream(song: Song): Song {
        // A local file already carries its own uri — the one path where the "live" part of
        // the contract costs nothing.
        val videoId = song.videoId ?: return song
        val stream = api.player(videoId)
        return song.copy(
            uri = stream.url,
            durationMs = stream.durationMs,
            format = stream.format,
        )
    }
}
