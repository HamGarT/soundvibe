package com.hamgar.soundvibe.domain.repository

import com.hamgar.soundvibe.domain.model.AlbumWriteResult
import com.hamgar.soundvibe.domain.model.MetadataWriteResult
import com.hamgar.soundvibe.domain.model.Song
import kotlinx.coroutines.flow.StateFlow

interface MusicLibraryRepository {
    /** Songs currently known to the library. Empty until the first [scan] completes. */
    val songs: StateFlow<List<Song>>

    /** Re-reads the device's audio files and returns after [songs] reflects the scan. */
    suspend fun scan()

    /**
     * Removes [song]'s file from the device and drops it from [songs].
     *
     * Returns false if it is still there — on Android the user is asked first and can decline.
     * The library is only updated on success, so a refusal leaves everything as it was.
     */
    suspend fun delete(song: Song): Boolean

    /**
     * Removes every song in [songs] and drops them from the library, returning the ones that
     * actually went.
     *
     * One call rather than a loop over [delete], because the platform can ask about a whole
     * batch at once — see [com.hamgar.soundvibe.data.mediasource.MediaFileDeleter]. The result
     * may be shorter than the input: on Android the user can decline the batch outright, and
     * below API 30 individual files can fail on their own.
     */
    suspend fun delete(songs: List<Song>): List<Song>

    /**
     * Rewrites [song]'s title, artist and album.
     *
     * On [MetadataWriteResult.Success] the library has already been updated, and the song it
     * carries is what [songs] now holds. Every other outcome leaves the library untouched and
     * names why, so the caller can tell a refusal apart from a failure.
     */
    suspend fun updateMetadata(
        song: Song,
        title: String,
        artist: String,
        album: String,
        cover: ByteArray? = null,
    ): MetadataWriteResult

    /**
     * Writes an album name and/or a cover into every track of an album at once.
     *
     * Separate from [updateMetadata] because the platform can ask for permission over a whole
     * set of files in one prompt, and because a batch can half-succeed — see [AlbumWriteResult].
     * Whatever was written is already in the library flow by the time this returns.
     */
    suspend fun updateAlbumMetadata(
        songs: List<Song>,
        album: String?,
        cover: ByteArray?,
    ): AlbumWriteResult
}
