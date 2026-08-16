package com.hamgar.soundvibe.domain.usecase.library

import com.hamgar.soundvibe.domain.model.Album
import com.hamgar.soundvibe.domain.model.artwork
import com.hamgar.soundvibe.domain.repository.MusicLibraryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Derives albums from the flat song list — there is no separate album store. */
class ObserveAlbumsUseCase(private val repository: MusicLibraryRepository) {
    operator fun invoke(): Flow<List<Album>> = repository.songs.map { songs ->
        songs
            .groupBy { it.album to it.artist }
            .map { (key, songsInAlbum) ->
                Album(
                    title = key.first,
                    artist = key.second,
                    // Any track on the album will do: each one resolves to the album's art
                    // when it carries no cover of its own.
                    cover = songsInAlbum.firstOrNull()?.artwork,
                    songs = songsInAlbum.sortedBy { it.trackNumber ?: Int.MAX_VALUE },
                )
            }
            .sortedBy { it.title.lowercase() }
    }
}
