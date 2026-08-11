package com.hamgar.soundvibe.data.sample

import com.hamgar.soundvibe.domain.model.AudioFormat
import com.hamgar.soundvibe.domain.model.Friend
import com.hamgar.soundvibe.domain.model.Playlist
import com.hamgar.soundvibe.domain.model.Song

/**
 * Demo content, not real data.
 *
 * The friends and playlists repositories are stubs (no presence server, no database — see
 * docs/ARCHITECTURE.md §4). Left empty they render Home as a blank page, which makes the
 * layout impossible to review, so they are seeded with the sample content from the design
 * spec instead.
 *
 * **This file is the whole of the fake data.** Deleting it and the two `= SampleContent.x`
 * defaults that reference it removes every trace; nothing else depends on it.
 *
 * Note what is deliberately *not* here: the on-device song library. Seeding that would put
 * unplayable tracks in the Songs list and in Recently played, where tapping one would fail —
 * those lists stay backed by a real device scan and are empty until one runs.
 */
object SampleContent {

    /** Referenced only as "what a friend is listening to" — never enqueued, so the
     *  [Song.uri] values are placeholders that intentionally point at nothing. */
    private fun demoSong(id: String, title: String, artist: String, album: String) = Song(
        id = id,
        uri = "demo://$id",
        title = title,
        artist = artist,
        album = album,
        durationMs = 3 * 60 * 1000L,
        format = AudioFormat.MP3,
        sizeBytes = 7_000_000L,
    )

    val friends: List<Friend> = listOf(
        Friend(
            id = "noa",
            displayName = "Noa",
            avatarUrl = null,
            nowPlaying = demoSong("s-ghost-girl", "ghost girl", "Lil Peep", "Come Over When You're Sober"),
            isInSync = true,
        ),
        Friend(
            id = "dev",
            displayName = "Dev",
            avatarUrl = null,
            nowPlaying = demoSong("s-star-shopping", "Star Shopping", "Lil Peep", "Star Shopping"),
        ),
        Friend(
            id = "kaya",
            displayName = "Kaya",
            avatarUrl = null,
            nowPlaying = demoSong("s-brightside", "The Brightside", "The Lumineers", "Brightside"),
        ),
        Friend(
            id = "marisol",
            displayName = "Marisol",
            avatarUrl = null,
            nowPlaying = demoSong("s-punkrocker", "Punkrocker", "Teddybears", "Soft Machine"),
        ),
    )

    // The three sample crates that used to live here are gone: they carried invented song ids,
    // so every one of them opened onto "none of this crate's tracks are on this device". The
    // real crates are seeded — empty and fillable — by PlaylistRepositoryImpl.
}
