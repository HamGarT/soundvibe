package com.hamgar.soundvibe.domain.repository

/**
 * This install's registration for push notifications.
 *
 * Narrow on purpose: the only thing the domain needs to say about push is "this device is no
 * longer this account's", and it has to be said while the session is still alive. Everything
 * else — obtaining the token, watching auth, retrying — belongs to the implementation in
 * `data`, which is where the platform messaging SDK lives.
 */
interface PushDeviceRegistry {

    /**
     * Detaches this device from the account that is signed in right now.
     *
     * Called by [com.hamgar.soundvibe.domain.usecase.auth.LogoutUseCase] *before* the session
     * is cleared, because deleting the registration is itself an authenticated call.
     */
    suspend fun unregisterCurrentDevice()
}
