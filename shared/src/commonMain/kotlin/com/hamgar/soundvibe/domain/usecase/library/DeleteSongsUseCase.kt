package com.hamgar.soundvibe.domain.usecase.library

import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.repository.MusicLibraryRepository

/**
 * Deletes a whole selection at once, returning the songs actually removed.
 *
 * Separate from [DeleteSongUseCase] rather than replacing it: the platform asks about a batch
 * in one step, so this is not a loop over the single-song case, and a caller that only ever
 * removes the track it is looking at should not have to build a list to say so.
 *
 * The result can be shorter than the request — the user may decline, and on older Android
 * individual files can fail — so callers should clear their selection from what came back
 * rather than assuming everything went.
 */
class DeleteSongsUseCase(private val repository: MusicLibraryRepository) {
    suspend operator fun invoke(songs: List<Song>): List<Song> = repository.delete(songs)
}
