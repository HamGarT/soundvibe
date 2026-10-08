package com.hamgar.soundvibe.domain.usecase.playback

import com.hamgar.soundvibe.domain.repository.PlaybackRepository
import kotlinx.coroutines.flow.Flow

/** One-shot announcements worth a snackbar, wherever in the app they happen. */
class ObservePlaybackNoticesUseCase(private val repository: PlaybackRepository) {
    operator fun invoke(): Flow<String> = repository.notices
}