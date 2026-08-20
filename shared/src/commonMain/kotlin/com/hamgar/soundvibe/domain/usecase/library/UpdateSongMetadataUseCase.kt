package com.hamgar.soundvibe.domain.usecase.library

import com.hamgar.soundvibe.core.artwork.CoverImagePicker
import com.hamgar.soundvibe.domain.model.MetadataWriteResult
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.repository.MusicLibraryRepository
import com.hamgar.soundvibe.domain.repository.PlaybackRepository

/**
 * Edits a track's title, artist, album and cover art, then pushes the result everywhere it is
 * held.
 *
 * The cover rides along with the three fields rather than having a writer of its own, because
 * one save should be one rewrite of the file and one consent dialog. A tag edit and a cover
 * change done separately would ask the user for permission twice to alter the same track.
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
    private val picker: CoverImagePicker,
    private val repository: MusicLibraryRepository,
    private val playbackRepository: PlaybackRepository,
) {

    /**
     * Opens the photo picker, so the editor never handles image bytes. Null means cancelled.
     *
     * Picking and saving are separate taps on purpose: the user chooses a picture, comes back
     * to the form, and may still change a field or cancel the whole edit. Nothing is written
     * until [invoke].
     */
    suspend fun pickCover(): ByteArray? = picker.pickAsJpeg()

    suspend operator fun invoke(
        song: Song,
        title: String,
        artist: String,
        album: String,
        cover: ByteArray? = null,
    ): MetadataWriteResult {
        val cleanTitle = title.trim()
        val cleanArtist = artist.trim()
        val cleanAlbum = album.trim()
        if (cleanTitle.isEmpty() || cleanArtist.isEmpty() || cleanAlbum.isEmpty()) {
            return MetadataWriteResult.Failed("Title, artist and album cannot be empty.")
        }

        // Nothing to write, but the caller asked to save — report success so the editor closes
        // as though it had, rather than showing a failure for a no-op. A picked cover is
        // always something to write, however identical the three fields are.
        val textUnchanged = cleanTitle == song.title &&
            cleanArtist == song.artist &&
            cleanAlbum == song.album
        if (textUnchanged && cover == null) {
            return MetadataWriteResult.Success(song)
        }

        val result = repository.updateMetadata(song, cleanTitle, cleanArtist, cleanAlbum, cover)
        // Only on success. A declined or failed write left the file alone, and pushing the
        // typed values into the player would show an edit that had not actually happened.
        if (result is MetadataWriteResult.Success) {
            playbackRepository.refreshSongMetadata(result.song)
        }
        return result
    }
}
