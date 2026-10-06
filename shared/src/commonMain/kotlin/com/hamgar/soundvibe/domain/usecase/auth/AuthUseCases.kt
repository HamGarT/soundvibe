package com.hamgar.soundvibe.domain.usecase.auth

import com.hamgar.soundvibe.domain.model.AuthState
import com.hamgar.soundvibe.domain.repository.AuthRepository
import com.hamgar.soundvibe.domain.repository.PushDeviceRegistry
import kotlinx.coroutines.flow.StateFlow

class ObserveAuthStateUseCase(private val repository: AuthRepository) {
    operator fun invoke(): StateFlow<AuthState> = repository.authState
}

/** Reads stored credentials once at startup, so the app knows whether it has an account. */
class RestoreSessionUseCase(private val repository: AuthRepository) {
    suspend operator fun invoke() = repository.restore()
}

/**
 * Re-reads stored credentials when a startup restore came up empty only because the Keystore
 * was temporarily unavailable (e.g. the device restarted and had not been unlocked). Runs when
 * the app returns to the foreground, so a reboot does not force a fresh sign-in.
 */
class RetryRestoreSessionUseCase(private val repository: AuthRepository) {
    suspend operator fun invoke() = repository.retryRestore()
}

class LoginUseCase(private val repository: AuthRepository) {
    suspend operator fun invoke(email: String, password: String) = repository.login(email, password)
}

class RegisterUseCase(private val repository: AuthRepository) {
    suspend operator fun invoke(username: String, email: String, password: String) =
        repository.register(username, email, password)
}

/**
 * Signs the user out, taking the push token with them.
 *
 * The order is the whole point: [PushDeviceRegistry.unregisterCurrentDevice] needs the
 * session that is about to be destroyed, because deleting the device row is an authenticated
 * call. Run afterwards it would find no token to authenticate with, and the phone would keep
 * receiving one person's friends after somebody else signed in on it.
 */
class LogoutUseCase(
    private val repository: AuthRepository,
    private val devices: PushDeviceRegistry,
) {
    suspend operator fun invoke() {
        devices.unregisterCurrentDevice()
        repository.logout()
    }
}

/**
 * A currently valid access token for calls to signaling, or null when there is no usable
 * session.
 *
 * Broadcasting and tuning in both need one, and both have to cope with null by sending the
 * user back to the sign-in sheet.
 */
class AccessTokenUseCase(private val repository: AuthRepository) {
    suspend operator fun invoke(): String? = repository.accessToken()
}
