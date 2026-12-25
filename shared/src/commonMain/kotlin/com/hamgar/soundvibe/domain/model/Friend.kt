package com.hamgar.soundvibe.domain.model

/**
 * A friend: who they are, plus their presence when anything is known about it.
 *
 * Friendships come from soundvibe-core; presence comes from signaling, which each host's phone
 * keeps current over its own WebSocket while it plays. Presence stays optional because most
 * friends are not listening at any given moment, and someone who never signs in never
 * announces anything at all.
 *
 * [nowPlaying] is non-null while they're "on the turntable" (actively listening); when null,
 * [lastPlayedAt] describes when they last were.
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
    /** Host's playback position at the latest presence update. */
    val positionMs: Long = 0L,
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
    /** Host's playback position at the latest presence update. */
    val positionMs: Long = 0L,
    val isHostPlaying: Boolean = true,
)
