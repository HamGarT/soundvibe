package com.hamgar.soundvibe.data.repository

import com.hamgar.soundvibe.core.common.logDebug
import com.hamgar.soundvibe.data.remote.friends.ShareSettingsApi
import com.hamgar.soundvibe.domain.model.ShareAudience
import com.hamgar.soundvibe.domain.repository.ShareSettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The audience setting, kept in step with soundvibe-core.
 *
 * Core is the authority — its permission check is what actually gates the audio, and this only
 * mirrors it so the screen has something to draw. Every change is written through before the
 * local copy moves, so a failed write leaves the switch showing what the server really thinks
 * rather than a promise it did not keep.
 */
class ShareSettingsRepositoryImpl(
    private val api: ShareSettingsApi,
) : ShareSettingsRepository {

    private val _audience = MutableStateFlow(ShareAudience.Everyone)
    override val audience: StateFlow<ShareAudience> = _audience.asStateFlow()

    /**
     * Friends with an exception on record, and what it says.
     *
     * Keyed by friend id. The boolean is the raw `excluded` column, not "can listen" — the
     * translation depends on the mode and is done in [canListen], where both are in hand.
     */
    private val _exceptions = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    override val exceptions: StateFlow<Map<String, Boolean>> = _exceptions.asStateFlow()

    override suspend fun refresh() {
        _audience.value = ShareAudience.from(api.shareMode())
        _exceptions.value = api.exceptions().associate { it.friendId to it.excluded }
    }

    override fun canListen(friendId: String): Boolean {
        val exception = _exceptions.value[friendId]
        return when (_audience.value) {
            // Everyone is in unless explicitly blocked.
            ShareAudience.Everyone -> exception != true
            // Nobody is in unless explicitly picked.
            ShareAudience.Chosen -> exception == false
            // The exceptions are still on record but say nothing: core denies outright.
            ShareAudience.NoOne -> false
        }
    }

    override suspend fun setAudience(audience: ShareAudience): Boolean {
        if (!api.setShareMode(audience.wireValue)) {
            logDebug(LOG, "the server refused the audience change")
            return false
        }
        _audience.value = audience
        // The exceptions are deliberately left alone. They mean the opposite thing under the
        // other mode, but they are the user's own picks: wiping them on a mode change would
        // quietly discard a list somebody built by hand, and switching back would not bring
        // it back.
        return true
    }

    override suspend fun setCanListen(friendId: String, canListen: Boolean): Boolean {
        val audience = _audience.value

        // Under each mode one of the two answers is simply the default, and the tidiest way to
        // say it is to have no row at all. Leaving a redundant exception behind would also
        // change meaning the moment the mode flipped.
        val isDefault = when (audience) {
            ShareAudience.Everyone -> canListen
            ShareAudience.Chosen -> !canListen
            ShareAudience.NoOne -> true
        }

        val ok = if (isDefault) {
            api.clearException(friendId)
        } else {
            // excluded is the raw column: true blocks under Everyone, false allows under Chosen.
            api.setException(friendId, excluded = audience == ShareAudience.Everyone)
        }

        if (!ok) {
            logDebug(LOG, "the server refused the change for $friendId")
            return false
        }

        _exceptions.value = _exceptions.value.toMutableMap().apply {
            if (isDefault) remove(friendId) else put(friendId, audience == ShareAudience.Everyone)
        }
        return true
    }

    private companion object {
        const val LOG = "[soundvibe-share]"
    }
}
