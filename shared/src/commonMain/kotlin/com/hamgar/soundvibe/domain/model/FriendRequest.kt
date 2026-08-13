package com.hamgar.soundvibe.domain.model

/**
 * An incoming friend request, waiting to be accepted or turned down.
 *
 * Only requests *received* are modelled. Ones the user sent are deliberately invisible: there
 * is nothing to do about them, and a list of people who have not answered yet reads as a
 * scoreboard of being ignored.
 */
data class FriendRequest(
    /** The friendship row to accept or reject — not the person. */
    val friendshipId: String,
    val userId: String,
    val username: String,
    val displayName: String,
    val avatarUrl: String?,
) {
    val handle: String get() = "@$username"
}
