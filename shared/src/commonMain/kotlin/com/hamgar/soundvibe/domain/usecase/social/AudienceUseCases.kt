package com.hamgar.soundvibe.domain.usecase.social

import com.hamgar.soundvibe.domain.model.ShareAudience
import com.hamgar.soundvibe.domain.repository.ShareSettingsRepository
import kotlinx.coroutines.flow.StateFlow

class ObserveAudienceUseCase(private val repository: ShareSettingsRepository) {
    operator fun invoke(): StateFlow<ShareAudience> = repository.audience
}

/** The raw exception rows. Screens usually want [CanFriendListenUseCase] instead. */
class ObserveAudienceExceptionsUseCase(private val repository: ShareSettingsRepository) {
    operator fun invoke(): StateFlow<Map<String, Boolean>> = repository.exceptions
}

class RefreshAudienceUseCase(private val repository: ShareSettingsRepository) {
    suspend operator fun invoke() = repository.refresh()
}

/** Whether one friend may hear the user, mode and exceptions taken together. */
class CanFriendListenUseCase(private val repository: ShareSettingsRepository) {
    operator fun invoke(friendId: String): Boolean = repository.canListen(friendId)
}

/** @return false when the server refused. */
class SetAudienceUseCase(private val repository: ShareSettingsRepository) {
    suspend operator fun invoke(audience: ShareAudience): Boolean = repository.setAudience(audience)
}

/** @return false when the server refused. */
class SetFriendCanListenUseCase(private val repository: ShareSettingsRepository) {
    suspend operator fun invoke(friendId: String, canListen: Boolean): Boolean =
        repository.setCanListen(friendId, canListen)
}
