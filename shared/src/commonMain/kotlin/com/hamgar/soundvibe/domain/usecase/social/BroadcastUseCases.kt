package com.hamgar.soundvibe.domain.usecase.social

import com.hamgar.soundvibe.domain.repository.BroadcastOutcome
import com.hamgar.soundvibe.domain.repository.BroadcastRepository
import kotlinx.coroutines.flow.StateFlow

/** Whether audio is actually going out, which happens only while somebody is listening. */
class ObserveBroadcastStateUseCase(private val repository: BroadcastRepository) {
    operator fun invoke(): StateFlow<Boolean> = repository.isBroadcasting
}

/**
 * Who is listening right now, as user ids.
 *
 * Pushed by signaling rather than counted locally: the phone never joins its own room.
 */
class ObserveListenersUseCase(private val repository: BroadcastRepository) {
    operator fun invoke(): StateFlow<List<String>> = repository.listeners
}

/** Whether the user has chosen to let friends see and join — what the SHARE button reflects. */
class ObserveSharingUseCase(private val repository: BroadcastRepository) {
    operator fun invoke(): StateFlow<Boolean> = repository.isSharing
}

/**
 * Turns sharing on or off.
 *
 * Does *not* start sending audio: signaling asks for that when a friend tunes in, so nothing
 * is uplinked while nobody is listening.
 */
class SetSharingUseCase(private val repository: BroadcastRepository) {
    suspend operator fun invoke(enabled: Boolean): BroadcastOutcome = repository.setSharing(enabled)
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
