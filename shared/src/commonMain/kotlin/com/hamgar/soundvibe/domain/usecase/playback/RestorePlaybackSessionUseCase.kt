package com.hamgar.soundvibe.domain.usecase.playback

import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.repository.MusicLibraryRepository
import com.hamgar.soundvibe.domain.repository.PlaybackRepository
import com.hamgar.soundvibe.domain.repository.PlaybackSessionRepository

/**
 * Puts the last session's queue back, paused where it stopped.
 *
 * Must run *after* the library scan: the session stores song ids, and resolving them needs
 * the library to know what is on the device.
 */
class RestorePlaybackSessionUseCase(
    private val sessions: PlaybackSessionRepository,
    private val library: MusicLibraryRepository,
    private val playback: PlaybackRepository,
) {
    suspend operator fun invoke() {
        // Something is already loaded — the user reached a track before the scan finished, and
        // restoring over it would yank playback out from under them.
        if (playback.playbackState.value.currentSong != null) return

        val session = sessions.load() ?: return
        val byId = library.songs.value.associateBy(Song::id)

        // Tracks deleted from the device since last launch simply drop out.
        val songs = session.songIds.mapNotNull(byId::get)
        if (songs.isEmpty()) return

        // Dropped tracks shift everything after them, so the index is re-derived from the id
        // rather than carried over. If the song that was playing is the one that went missing,
        // the queue resumes from its start.
        val index = songs.indexOfFirst { it.id == session.currentSongId }.takeIf { it >= 0 } ?: 0
        val positionMs = if (index == 0 && session.currentIndex != 0) 0L else session.positionMs

        playback.restore(
            songs = songs,
            startIndex = index,
            positionMs = positionMs,
            shuffle = session.shuffle,
            repeatMode = session.repeatMode,
        )
    }
}
