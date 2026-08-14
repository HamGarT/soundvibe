package com.hamgar.soundvibe.domain.model

/**
 * Who is allowed to hear what the user is playing.
 *
 * The wire values are the ones soundvibe-core stores in `users.share_default`, and they are
 * spelled out here rather than derived from the enum name because the column has a CHECK
 * constraint on exactly those three strings — renaming a constant must not be able to break
 * the API.
 */
enum class ShareAudience(val wireValue: String) {
    /** Every accepted friend, except anyone explicitly blocked. */
    Everyone("all_friends"),

    /** Nobody, except the friends explicitly picked. */
    Chosen("selected_only"),

    /** Nobody at all, whatever the exceptions say. */
    NoOne("nobody"),

    ;

    companion object {
        /**
         * Falls back to [Everyone], which is core's own column default — so an unknown value
         * from a newer server reads as the setting a fresh account starts with, rather than
         * silently locking the user out of sharing.
         */
        fun from(wireValue: String?): ShareAudience =
            entries.firstOrNull { it.wireValue == wireValue } ?: Everyone
    }
}

/**
 * How one friend is treated, given the current [ShareAudience].
 *
 * The underlying exception row means opposite things depending on the mode — `excluded = true`
 * blocks under [ShareAudience.Everyone], `excluded = false` allows under [ShareAudience.Chosen]
 * — which is confusing to carry around. This collapses it to the only question a screen
 * actually asks: can this person hear me?
 */
data class FriendAudience(
    val friend: Friend,
    val canListen: Boolean,
)
