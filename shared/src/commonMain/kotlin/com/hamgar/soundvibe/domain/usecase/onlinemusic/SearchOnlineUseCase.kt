package com.hamgar.soundvibe.domain.usecase.onlinemusic

import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.repository.OnlineMusicRepository

/**
 * One internet search, trimmed to what was actually typed.
 *
 * The trim is here rather than in the screen so a query of `" daft punk "` and `"daft punk"`
 * are the same search everywhere — including wherever else a search entry point is added.
 */
class SearchOnlineUseCase(private val online: OnlineMusicRepository) {

    suspend operator fun invoke(query: String): List<Song> = online.search(query.trim())
}
