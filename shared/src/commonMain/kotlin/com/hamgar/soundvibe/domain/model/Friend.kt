package com.hamgar.soundvibe.domain.model

/**
 * A friend's real-time presence. [nowPlaying] is non-null while they're "on the
 * turntable" (actively listening); when null, [lastPlayedAt] describes when they
 * last were.
 */
data class Friend(
    val id: String,
    val displayName: String,
    val avatarUrl: String?,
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
