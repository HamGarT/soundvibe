package com.hamgar.soundvibe.service

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.hamgar.soundvibe.data.push.PushRegistrar
import com.hamgar.soundvibe.notification.FriendLiveNotifications
import org.koin.android.ext.android.inject

/**
 * Where FCM reaches this app: a rotated token, and a message that arrived while the app is in
 * the foreground.
 *
 * Nothing decides anything here. Who was worth telling, and whether telling them again so soon
 * is reasonable, was settled in soundvibe-core before the message was sent — this end only
 * displays it. That split is deliberate: the phone has no way to know who a friend's other
 * friends are, and no business finding out.
 */
class SoundvibeMessagingService : FirebaseMessagingService() {

    private val pushRegistrar: PushRegistrar by inject()

    /**
     * FCM minted a new token for this install — a restore onto a new phone, cleared app data,
     * or a periodic rotation.
     *
     * The old one is dead from this moment, so this has to reach the server or the user
     * quietly stops receiving anything. [PushRegistrar] holds it only if somebody is signed
     * in; otherwise the next sign-in picks up whatever the token is by then.
     */
    override fun onNewToken(token: String) {
        pushRegistrar.onTokenRotated(token)
    }

    /**
     * Called for a message that arrives while the app is in the foreground.
     *
     * Backgrounded, the system posts the `notification` block itself and this never runs — so
     * the two paths have to produce the same thing, which is why the text comes off the wire
     * in both cases rather than being rebuilt here from `data`.
     */
    override fun onMessageReceived(message: RemoteMessage) {
        if (message.data[FriendLiveNotifications.EXTRA_TYPE] != FriendLiveNotifications.TYPE_FRIEND_LIVE) {
            // Not ours. Nothing else sends to this app today, but silently posting whatever
            // arrives would make any future message type look like a friend going live.
            return
        }

        val notification = message.notification
        FriendLiveNotifications.post(
            context = this,
            hostId = message.data[FriendLiveNotifications.EXTRA_HOST_ID],
            title = notification?.title ?: "A friend is playing",
            body = notification?.body.orEmpty(),
        )
    }
}
