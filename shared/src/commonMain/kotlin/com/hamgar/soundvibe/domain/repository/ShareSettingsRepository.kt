package com.hamgar.soundvibe.domain.repository

import com.hamgar.soundvibe.domain.model.ShareAudience
import kotlinx.coroutines.flow.StateFlow

/**
 * Who may hear what this user is playing.
 *
 * A mirror of soundvibe-core, never the authority: core's permission check is what actually
 * gates both the audio and the fact that the user is listening at all. Nothing here can grant
 * access — it only records what the user asked for.
 */
interface ShareSettingsRepository {
    val audience: StateFlow<ShareAudience>

    /**
     * Friends with an exception on record, keyed by id, holding the raw `excluded` column.
     *
     * Raw because the column means opposite things under the two modes; [canListen] is the
     * one that answers the question screens actually have.
     */
    val exceptions: StateFlow<Map<String, Boolean>>

    /** Reads the mode and the exceptions from the server. */
    suspend fun refresh()

    /** Whether this friend can hear the user, given the mode and the exceptions together. */
    fun canListen(friendId: String): Boolean

    /** @return false when the server refused, leaving the local copy untouched. */
    suspend fun setAudience(audience: ShareAudience): Boolean

    /** @return false when the server refused, leaving the local copy untouched. */
    suspend fun setCanListen(friendId: String, canListen: Boolean): Boolean
}
