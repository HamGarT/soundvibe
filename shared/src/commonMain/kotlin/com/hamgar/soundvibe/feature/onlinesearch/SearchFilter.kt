package com.hamgar.soundvibe.feature.onlinesearch

import com.hamgar.soundvibe.domain.model.OnlineSearchRowType

/**
 * The chips above the results: which kinds of row each one keeps.
 *
 * Client-side on purpose — one search response already mixes every type YouTube Music
 * found, so a chip is a view over answers already in hand rather than another request the
 * user pays for per tap. [ALL] is the default and keeps every row type.
 */
enum class SearchFilter(val label: String) {
    ALL("All"),
    SONGS("Songs"),
    VIDEOS("Videos"),
    ALBUMS("Albums"),
    ARTISTS("Artists"),
    PLAYLISTS("Playlists");

    fun matches(type: OnlineSearchRowType): Boolean = when (this) {
        ALL -> true
        SONGS -> type == OnlineSearchRowType.SONG
        VIDEOS -> type == OnlineSearchRowType.VIDEO || type == OnlineSearchRowType.EPISODE
        ALBUMS -> type == OnlineSearchRowType.ALBUM || type == OnlineSearchRowType.SINGLE
        ARTISTS -> type == OnlineSearchRowType.ARTIST
        PLAYLISTS -> type == OnlineSearchRowType.PLAYLIST
    }
}
