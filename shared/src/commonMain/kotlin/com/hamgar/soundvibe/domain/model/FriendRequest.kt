package com.hamgar.soundvibe.domain.model

/**
 * A friend request that nobody has answered yet, in either direction.
 *
 * One type for both because they carry the same thing — the row to act on, plus the profile of
 * the *other* person — and differ only in what can be done with them: a received one is
 * accepted or turned down, a sent one is cancelled.
 *
 * Sent requests used to be deliberately unmodelled, on the grounds that a list of people who
 * have not answered yet reads as a scoreboard of being ignored. What changed is that there is
 * now something to do about them: a request sent to a mistyped handle cannot be taken back,
 * and because a duplicate collides with the unique index on the pair, that pair stays stuck
 * until the stranger answers. Cancelling is the fix, and it needs somewhere to be done from.
 * They live on their own screen rather than in the roster, so the friends page stays a list of
 * what people are playing.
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
