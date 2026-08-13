package com.hamgar.soundvibe.domain.model

/**
 * A friend: who they are, plus their presence when anything is known about it.
 *
 * Presence is entirely optional today because **no server reports it yet** — the WebSocket
 * layer that would carry "what is X playing" is not built. Friendships come from
 * soundvibe-core and are real; everyone simply shows as offline until presence exists.
 *
 * Originally this modelled presence only. [nowPlaying] is non-null while they're "on the
 * turntable" (actively listening); when null, [lastPlayedAt] describes when they
 * last were.
 */
data class Friend(
    val id: String,
    val displayName: String,
    val avatarUrl: String?,
    /** The handle friends use to find each other, without the `@`. */
    val username: String = "",
    /**
     * The friendship row on the server, needed to remove it.
     *
     * Distinct from [id], which is the *person*: unfriending targets the relationship, and a
     * person can be re-added later under a new one.
     */
    val friendshipId: String? = null,
    val nowPlaying: Song? = null,
    val isInSync: Boolean = false,
    val lastPlayedSong: Song? = null,
    val lastPlayedAt: Long? = null,
) {
    val isOnline: Boolean get() = nowPlaying != null
}

/** A shared listening room the current user has joined ("tune-in"). */
data class ListeningSession(
    val id: String,
    val host: Friend,
    val currentSong: Song?,
    val isInSync: Boolean,
)
