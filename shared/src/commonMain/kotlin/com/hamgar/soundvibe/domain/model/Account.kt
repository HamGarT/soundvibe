package com.hamgar.soundvibe.domain.model

/**
 * The signed-in user's own account.
 *
 * [username] is the handle friends use to find each other ("add me, I'm @hamer"). The server
 * lowercases and trims it on both registration and lookup, so case never matters, and it
 * cannot be changed after signup — a handle someone gave a friend out loud should not quietly
 * come to mean somebody else. [displayName] is the part users are free to change.
 */
data class Account(
    val id: String,
    val username: String,
    val displayName: String?,
) {
    /** The handle as it should be shown: `@hamer`. The `@` is presentation, never stored. */
    val handle: String get() = "@$username"
}

/**
 * Whether the app currently has an account behind it.
 *
 * The app is deliberately usable without one — playing your own files needs no server — so
 * this starts [Unknown] while stored credentials are checked, and most of the app never looks
 * at it. Only the social parts do: the friends screen, adding a friend, and broadcasting.
 */
sealed interface AuthState {
    /** Stored credentials have not been read yet. Nothing should be gated on this. */
    data object Unknown : AuthState

    data object SignedOut : AuthState

    data class SignedIn(val account: Account) : AuthState
}
