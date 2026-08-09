package com.hamgar.soundvibe.domain.usecase.settings

import com.hamgar.soundvibe.domain.model.AppSettings
import com.hamgar.soundvibe.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.StateFlow

class ObserveSettingsUseCase(private val repository: SettingsRepository) {
    operator fun invoke(): StateFlow<AppSettings> = repository.settings
}

class UpdateSettingsUseCase(private val repository: SettingsRepository) {
    operator fun invoke(transform: (AppSettings) -> AppSettings) = repository.update(transform)
}
