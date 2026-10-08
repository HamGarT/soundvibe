package com.hamgar.soundvibe.feature.playlists

/**
 * The two shelves the Library screen holds.
 *
 * [CRATES] is what the user built — playlists. [ALBUMS] is what the files came with, grouped by
 * album/artist off the same song list the rest of the library reads. They live on one
 * destination rather than two tabs in the bar because they answer the same question ("what do I
 * put on?") and neither alone fills a tab: a fresh install has no crates at all, and a library
 * of loose files has no albums worth the name.
 */
enum class CratesTab(val label: String) {
    CRATES("Playlists"),
    ALBUMS("Albums"),
}
