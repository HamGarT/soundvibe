package com.hamgar.soundvibe.feature.auth

/**
 * Why the user is being asked to sign in.
 *
 * The sheet is never reached by choice — it interrupts something the user was trying to do, so
 * it says which thing. "Sign in" on its own, in an app that has never mentioned accounts,
 * reads as a wall; naming the reason makes it a step.
 */
enum class AuthReason {
    /** Opening the friends screen. */
    SeeFriends,

    /** Adding someone by handle. */
    AddFriend,

    /** Letting friends listen along. */
    Broadcast,
    ;

    val explanation: String
        get() = when (this) {
            SeeFriends -> "Your friends and what they're playing live on your account."
            AddFriend -> "You need an account so friends can find you by your handle."
            Broadcast -> "An account is how friends know it's you they're listening to."
        }
}

/** Sign in to an existing account, or make a new one. */
enum class AuthMode { SignIn, Register }

data class AuthUiState(
    val mode: AuthMode = AuthMode.SignIn,
    val reason: AuthReason = AuthReason.SeeFriends,
    val username: String = "",
    val email: String = "",
    val password: String = "",
    val isSubmitting: Boolean = false,
    /** A message about the whole attempt — wrong password, server down. */
    val error: String? = null,
    /** Per-field complaints from the server, keyed by the field name it used. */
    val fieldErrors: Map<String, String> = emptyMap(),
    val isDone: Boolean = false,
) {

    val isRegistering: Boolean get() = mode == AuthMode.Register

    /**
     * Whether the button is worth pressing.
     *
     * Only obvious emptiness is checked here. The real rules — password length, whether a
     * handle is taken, what counts as an email — belong to the server, and duplicating them in
     * the client would only create a second opinion that drifts.
     */
    val canSubmit: Boolean
        get() = !isSubmitting &&
            email.isNotBlank() &&
            password.isNotBlank() &&
            (!isRegistering || username.isNotBlank())
}
