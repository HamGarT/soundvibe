package com.hamgar.soundvibe.domain.usecase.social

import com.hamgar.soundvibe.domain.repository.BroadcastOutcome
import com.hamgar.soundvibe.domain.repository.BroadcastRepository
import kotlinx.coroutines.flow.StateFlow

class ObserveBroadcastStateUseCase(private val repository: BroadcastRepository) {
    operator fun invoke(): StateFlow<Boolean> = repository.isBroadcasting
}

class StartBroadcastUseCase(private val repository: BroadcastRepository) {
    suspend operator fun invoke(): BroadcastOutcome = repository.start()
}

class StopBroadcastUseCase(private val repository: BroadcastRepository) {
    operator fun invoke() = repository.stop()
}

/** Whether this device can share at all — see [BroadcastRepository.isSupported]. */
class CanBroadcastUseCase(private val repository: BroadcastRepository) {
    operator fun invoke(): Boolean = repository.isSupported
}

/** The last error that ended a broadcast, so the screen can say why it stopped. */
class ObserveBroadcastErrorUseCase(private val repository: BroadcastRepository) {
    operator fun invoke(): StateFlow<String?> = repository.lastError
}
