package com.hamgar.soundvibe.data.repository

import com.hamgar.soundvibe.core.common.logDebug
import com.hamgar.soundvibe.core.network.Server
import com.hamgar.soundvibe.data.streaming.BroadcastController
import com.hamgar.soundvibe.domain.repository.AuthRepository
import com.hamgar.soundvibe.domain.repository.BroadcastOutcome
import com.hamgar.soundvibe.domain.repository.BroadcastRepository
import kotlinx.coroutines.flow.StateFlow

class BroadcastRepositoryImpl(
    private val controller: BroadcastController,
    private val auth: AuthRepository,
) : BroadcastRepository {

    override val isBroadcasting: StateFlow<Boolean> = controller.isBroadcasting

    override val isSupported: Boolean get() = controller.isSupported()

    override val lastError: StateFlow<String?> = controller.lastError

    override suspend fun start(): BroadcastOutcome {
        // Logged at every exit: the failures here happen *before* the socket opens, so
        // BroadcastClient's own logging never sees them and a refusal looks like nothing
        // happening at all.
        if (!controller.isSupported()) {
            logDebug(LOG, "no Opus encoder on this device")
            return BroadcastOutcome.Unsupported
        }

        // Fetched here rather than held by the controller: signaling authenticates the socket
        // with a core access token, and those expire in about fifteen minutes.
        val token = auth.accessToken()
        if (token == null) {
            logDebug(LOG, "no access token — signed out or refresh failed")
            return BroadcastOutcome.NeedsAccount
        }

        logDebug(LOG, "starting, url=${Server.broadcastUrl}")
        return if (controller.start(Server.broadcastUrl, token)) {
            BroadcastOutcome.Started
        } else {
            // Names the actual cause where there is one — an encoder that rejected the
            // format is worth saying out loud rather than hiding behind "couldn't start".
            val reason = controller.failureReason
            logDebug(LOG, "controller refused to start: ${reason ?: "no reason given"}")
            BroadcastOutcome.Failed(reason?.let { "Couldn't start sharing: $it" } ?: "Couldn't start sharing.")
        }
    }

    override fun stop() {
        logDebug(LOG, "stopping")
        controller.stop()
    }

    private companion object {
        const val LOG = "[soundvibe-broadcast]"
    }
}
