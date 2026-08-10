package com.hamgar.soundvibe.domain.usecase.library

import com.hamgar.soundvibe.domain.model.MetadataWriteResult
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.repository.MusicLibraryRepository
import com.hamgar.soundvibe.domain.repository.PlaybackRepository

/**
 * Edits a track's title, artist and album, then pushes the result everywhere it is held.
 *
 * Blank fields are rejected here rather than in the UI, so every caller gets the same rule: a
 * track with an empty title is one the user can no longer find, and the platform will happily
 * store the empty string. Whitespace is trimmed for the same reason — a trailing space is
 * invisible in the editor and turns into a sort order nobody asked for.
 *
 * **Two repositories, because a [Song] lives in two places.** The library owns the scanned
 * list; playback owns its own copies, taken when tracks were enqueued. Writing tags updates
 * only the first, which is why an edit used to need an app restart before the player caught up.
 * Fanning out here rather than inside [MusicLibraryRepository] keeps the two repositories
 * independent of each other — the library has no business knowing a player exists.
 */
class UpdateSongMetadataUseCase(
    private val repository: MusicLibraryRepository,
    private val playbackRepository: PlaybackRepository,
) {
    suspend operator fun invoke(
        song: Song,
        title: String,
        artist: String,
        album: String,
    ): MetadataWriteResult {
        val cleanTitle = title.trim()
        val cleanArtist = artist.trim()
        val cleanAlbum = album.trim()
        if (cleanTitle.isEmpty() || cleanArtist.isEmpty() || cleanAlbum.isEmpty()) {
            return MetadataWriteResult.Failed("Title, artist and album cannot be empty.")
        }

        // Nothing to write, but the caller asked to save — report success so the editor closes
        // as though it had, rather than showing a failure for a no-op.
        if (cleanTitle == song.title && cleanArtist == song.artist && cleanAlbum == song.album) {
            return MetadataWriteResult.Success(song)
        }

        val result = repository.updateMetadata(song, cleanTitle, cleanArtist, cleanAlbum)
        // Only on success. A declined or failed write left the file alone, and pushing the
        // typed values into the player would show an edit that had not actually happened.
        if (result is MetadataWriteResult.Success) {
            playbackRepository.refreshSongMetadata(result.song)
        }
        return result
    }
}
