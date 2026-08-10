package com.hamgar.soundvibe.domain.model

/**
 * The outcome of a tag write.
 *
 * A sealed result rather than a boolean because the three ways this ends need three different
 * things from the UI. A decline is not an error and should say nothing; a platform that cannot
 * write tags at all should say so once rather than look like a transient failure; and a real
 * failure carries a reason worth putting in front of the user, since "could not save" with no
 * cause is untriageable for them and for us.
 */
sealed interface MetadataWriteResult {

    /** The tags were written and the library has been updated. */
    data class Success(val song: Song) : MetadataWriteResult

    /** The user was asked for permission and said no. Nothing happened. */
    data object Declined : MetadataWriteResult

    /** Tag writing is not implemented on this platform. */
    data object Unsupported : MetadataWriteResult

    /** [reason] is shown to the user, so it should name the cause, not the operation. */
    data class Failed(val reason: String) : MetadataWriteResult
}
