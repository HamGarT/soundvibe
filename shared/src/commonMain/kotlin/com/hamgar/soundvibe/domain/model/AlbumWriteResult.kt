package com.hamgar.soundvibe.domain.model

/**
 * The outcome of retagging every track of an album at once.
 *
 * Separate from [MetadataWriteResult] because a batch has an outcome that a single write does
 * not: some of it worked. An album is whatever MediaStore grouped together, so it can easily
 * hold one track in a container whose tags cannot be written while the other eleven are
 * ordinary MP3s — and reporting that as a flat failure would be a lie about the eleven.
 */
sealed interface AlbumWriteResult {

    /** Every track was written. [songs] carries them with their new values. */
    data class Success(val songs: List<Song>) : AlbumWriteResult

    /**
     * Some tracks were written and some were not.
     *
     * [songs] holds only the ones that were, so the library can be patched with exactly what
     * changed. [reason] is the first failure's reason, which is what the user is shown: with
     * a mixed album the causes are nearly always the same one repeated.
     */
    data class Partial(
        val songs: List<Song>,
        val failedCount: Int,
        val reason: String,
    ) : AlbumWriteResult

    /** The user was asked for permission and said no. Nothing was written. */
    data object Declined : AlbumWriteResult

    /** Tag writing is not implemented on this platform. */
    data object Unsupported : AlbumWriteResult

    /** Nothing was written, for a reason worth showing. */
    data class Failed(val reason: String) : AlbumWriteResult
}
