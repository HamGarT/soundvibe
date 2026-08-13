package com.hamgar.soundvibe.feature.friends

import com.hamgar.soundvibe.domain.model.Friend
import com.hamgar.soundvibe.domain.model.FriendRequest
import com.hamgar.soundvibe.domain.model.ListeningSession

data class FriendsUiState(
    val activeSession: ListeningSession? = null,
    val online: List<Friend> = emptyList(),
    val offline: List<Friend> = emptyList(),
    /** Requests received and unanswered. Shown above the roster — they need an answer. */
    val requests: List<FriendRequest> = emptyList(),
    val isLoading: Boolean = false,
    val addSheetOpen: Boolean = false,
    val handleInput: String = "",
    val isSubmitting: Boolean = false,
    /** Result of the last add attempt, success or failure, shown in the sheet. */
    val addMessage: String? = null,
    val addFailed: Boolean = false,
) {
    val hasAnybody: Boolean get() = online.isNotEmpty() || offline.isNotEmpty()

    val canSubmitHandle: Boolean
        get() = !isSubmitting && handleInput.removePrefix("@").isNotBlank()
}
