package com.hamgar.soundvibe.domain.usecase.library

import com.hamgar.soundvibe.core.artwork.CoverImagePicker
import com.hamgar.soundvibe.domain.model.AlbumWriteResult
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.repository.MusicLibraryRepository
import com.hamgar.soundvibe.domain.repository.PlaybackRepository

/**
 * Applies an album's name and cover to every track in it.
 *
 * **An album is not a thing that can be edited.** It is a grouping the library derives from
 * the tags of the files, so "renaming the album" is writing the same album tag into each of
 * its tracks, and "changing its cover" is writing the same picture into each of them. That is
 * what the warning in front of this screen is telling the user, and it is why this takes the
 * list of songs rather than an album id.
 *
 * A blank name is rejected the way [UpdateSongMetadataUseCase] rejects one: the platform would
 * store the empty string quite happily, and the album would then be indistinguishable from
 * every other untagged file on the device.
 */
class UpdateAlbumMetadataUseCase(
    private val picker: CoverImagePicker,
    private val repository: MusicLibraryRepository,
    private val playbackRepository: PlaybackRepository,
) {

    /** Opens the picker, so the caller never handles image bytes. Null means cancelled. */
    suspend fun pickCover(): ByteArray? = picker.pickAsJpeg()

    suspend operator fun invoke(
        songs: List<Song>,
        album: String,
        cover: ByteArray?,
    ): AlbumWriteResult {
        if (songs.isEmpty()) return AlbumWriteResult.Failed("This album has no tracks.")

        val cleanAlbum = album.trim()
        if (cleanAlbum.isEmpty()) return AlbumWriteResult.Failed("The album name cannot be empty.")

        // Only what actually differs goes to the writer. Rewriting an unchanged album name
        // into twelve files means twelve rewrites of twelve containers for no change at all,
        // and every one of them is a chance for a file to come back worse than it went in.
        val nameChanged = songs.any { it.album != cleanAlbum }
        if (!nameChanged && cover == null) return AlbumWriteResult.Success(songs)

        val result = repository.updateAlbumMetadata(
            songs = songs,
            album = cleanAlbum.takeIf { nameChanged },
            cover = cover,
        )

        val written = when (result) {
            is AlbumWriteResult.Success -> result.songs
            is AlbumWriteResult.Partial -> result.songs
            else -> emptyList()
        }
        written.forEach { playbackRepository.refreshSongMetadata(it) }
        return result
    }
}
