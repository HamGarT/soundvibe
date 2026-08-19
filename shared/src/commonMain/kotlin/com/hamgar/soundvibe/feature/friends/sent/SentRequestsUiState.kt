package com.hamgar.soundvibe.feature.friends.sent

import com.hamgar.soundvibe.domain.model.FriendRequest

data class SentRequestsUiState(
    /** Requests this user sent that nobody has answered yet, newest first. */
    val requests: List<FriendRequest> = emptyList(),
    val isLoading: Boolean = false,
    /**
     * Friendship ids with a cancel in flight.
     *
     * A set rather than a single "busy" flag: the list is small but a slow connection makes it
     * easy to tap two rows before either answers, and one flag would disable both while only
     * one of them is actually going.
     */
    val cancelling: Set<String> = emptySet(),
    /**
     * Why the last load failed, or null.
     *
     * Shown above the list rather than replacing it, for the same reason as the roster: an
     * empty list and a failed load look identical otherwise, and "nobody is waiting on you"
     * is a very different message from "we could not check".
     */
    val error: String? = null,
) {
    val isEmpty: Boolean get() = requests.isEmpty() && !isLoading && error == null
}
