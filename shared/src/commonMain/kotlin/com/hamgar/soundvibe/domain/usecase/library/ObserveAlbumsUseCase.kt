package com.hamgar.soundvibe.domain.usecase.library

import com.hamgar.soundvibe.domain.model.Album
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.model.artwork
import com.hamgar.soundvibe.domain.repository.MusicLibraryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Derives albums from the flat song list — there is no separate album store. */
class ObserveAlbumsUseCase(private val repository: MusicLibraryRepository) {
    operator fun invoke(): Flow<List<Album>> = repository.songs.map(::groupIntoAlbums)
}

/** What an untagged album and an untagged artist come back as, from both scanners. */
private val UnknownAlbumNames = setOf("", "unknown album", "unknown", "<unknown>")
private const val UnknownArtist = "Unknown artist"
private const val VariousArtists = "Various artists"

/**
 * The tracks of one album.
 *
 * The old key — album title *plus* artist — is the bug this replaces: it split a record across
 * its own tracks the moment they credited different people, which is every compilation, every
 * soundtrack, and any album with one guest on it. Three keys are used instead, in this order:
 *
 * 1. The album title, normalised for case and stray whitespace. Title *alone*, deliberately:
 *    merging two same-named albums by different artists ("Greatest Hits") is a rarer and much
 *    milder wrong answer than splitting one album into six.
 * 2. [Song.albumId] — the platform's own grouping, MediaStore's `ALBUM_ID` — when the title is
 *    missing or a placeholder. On Android that id is derived from where the files sit as well as
 *    what they are tagged with, so a folder of untitled rips still comes out as one record.
 * 3. The artist, when there is neither. Otherwise every loose untagged file on the device would
 *    pile into a single "Unknown album"; one per artist is at least a shelf someone could use.
 */
private fun albumKey(song: Song): String {
    val title = song.album.normalizeTag()
    if (title !in UnknownAlbumNames) return "title:$title"
    return song.albumId?.takeIf { it.isNotBlank() }?.let { "id:$it" }
        ?: "artist:${song.artist.normalizeTag()}"
}

/** Case and whitespace only. Nothing here should change what the user sees, just what matches. */
private fun String.normalizeTag(): String = trim().lowercase().replace(WHITESPACE, " ")

private val WHITESPACE = Regex("\\s+")

/**
 * Whoever the album is by.
 *
 * The most-credited artist wins, but only if it is on at least half the tracks: an album with a
 * guest or two is still *by* its main artist, while a compilation where no one holds a majority
 * is by nobody in particular and says so. Ties go to the first, which — the tracks being in
 * track order — is the one that opens the record.
 */
private fun albumArtist(tracks: List<Song>): String {
    val credits = tracks
        .map { it.artist.trim().ifEmpty { UnknownArtist } }
        .groupingBy { it }
        .eachCount()
    val (artist, count) = credits.maxByOrNull { it.value } ?: return UnknownArtist
    return if (count * 2 >= tracks.size) artist else VariousArtists
}

/**
 * Split out from the flow so it can be tested against a plain list — and so the grouping rules
 * live in one readable place rather than inside a `map`.
 */
internal fun groupIntoAlbums(songs: List<Song>): List<Album> = songs
    .groupBy(::albumKey)
    .map { (key, tracks) ->
        // Track order first, then title for the files that carry no track number — otherwise
        // the running order would be whatever order the scanner happened to read the folder in.
        val ordered = tracks.sortedWith(
            compareBy({ it.trackNumber ?: Int.MAX_VALUE }, { it.title.lowercase() }),
        )
        Album(
            id = key,
            // Whichever spelling the first track uses. The key is normalised; the label is not,
            // so the album keeps the capitalisation its tags were written with.
            title = ordered.first().album,
            artist = albumArtist(ordered),
            // The first track that resolves to a picture, rather than simply the first track:
            // on an album ripped with art on only some files, "the first one" is often the one
            // without it.
            cover = ordered.firstOrNull { it.albumArtUri != null }?.artwork
                ?: ordered.firstOrNull()?.artwork,
            songs = ordered,
        )
    }
    .sortedWith(compareBy({ it.title.lowercase() }, { it.artist.lowercase() }))
