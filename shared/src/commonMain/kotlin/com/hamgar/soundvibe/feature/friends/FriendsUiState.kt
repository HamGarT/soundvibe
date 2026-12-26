package com.hamgar.soundvibe.feature.friends

import com.hamgar.soundvibe.domain.model.Friend
import com.hamgar.soundvibe.domain.model.FriendRequest
import com.hamgar.soundvibe.domain.model.ListeningSession
import com.hamgar.soundvibe.domain.model.Account
import com.hamgar.soundvibe.domain.model.PlaybackState

data class FriendsUiState(
    val activeSession: ListeningSession? = null,
    val selfAccount: Account? = null,
    val selfPlayback: PlaybackState = PlaybackState.Idle,
    val online: List<Friend> = emptyList(),
    val offline: List<Friend> = emptyList(),
    /** Requests received and unanswered. Shown above the roster — they need an answer. */
    val requests: List<FriendRequest> = emptyList(),
    /**
     * How many requests this user sent and nobody answered.
     *
     * A count, not the list: the entry row is all this page shows of them, and pulling the
     * rows in here would put a scoreboard of unanswered requests on the roster — which is why
     * they live on their own screen in the first place.
     */
    val sentRequestCount: Int = 0,
    /**
     * The friend a removal is being confirmed for, or null.
     *
     * The whole [Friend] and not just an id, because the dialog names them — and because a
     * removal confirmed after the roster refreshed underneath must still be about the person
     * the user was looking at.
     */
    val pendingRemoval: Friend? = null,
    val isLoading: Boolean = false,
    val addSheetOpen: Boolean = false,
    val handleInput: String = "",
    val isSubmitting: Boolean = false,
    /** Result of the last add attempt, success or failure, shown in the sheet. */
    val addMessage: String? = null,
    val addFailed: Boolean = false,
    /**
     * Why the last refresh failed, or null if it did not.
     *
     * Shown above the roster rather than replacing it: the list on screen is still the last
     * true answer, and blanking it would turn "we could not check" into "nobody is here".
     * Cleared by the next refresh that succeeds — including the background poll, so the notice
     * disappears on its own once the connection comes back.
     */
    val refreshError: String? = null,
) {
    val hasAnybody: Boolean get() = online.isNotEmpty() || offline.isNotEmpty()

    val canSubmitHandle: Boolean
        get() = !isSubmitting && handleInput.removePrefix("@").isNotBlank()
}
