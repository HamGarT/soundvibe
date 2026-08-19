package com.hamgar.soundvibe.notification

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.hamgar.soundvibe.MainActivity
import com.hamgar.soundvibe.R

/**
 * The push notifications this app can show: their channels, and how one is posted.
 *
 * Channel ids are shared with soundvibe-core, which sets `android.notification.channel_id` on
 * every message. They have to agree — Android 8+ drops a notification addressed to a channel
 * that does not exist, silently, with nothing in logcat that points at the cause.
 *
 * Two channels rather than one because they are two different things to switch off. Somebody
 * tired of hearing that a friend put a record on still wants to know that a person added
 * them, and with a single channel that choice does not exist.
 */
object PushNotifications {

    /** Must match `push.ChannelFriendsLive` in soundvibe-core. */
    const val CHANNEL_FRIENDS_LIVE = "friends_live"

    /** Must match `push.ChannelFriendRequests` in soundvibe-core. */
    const val CHANNEL_FRIEND_REQUESTS = "friend_requests"

    /** Extras the tap carries through to [MainActivity]. Named as the server's `data` keys. */
    const val EXTRA_TYPE = "type"
    const val EXTRA_HOST_ID = "host_id"
    const val EXTRA_FROM_ID = "from_id"

    /** The values of [EXTRA_TYPE] this app acts on. Anything else is ignored. */
    const val TYPE_FRIEND_LIVE = "friend_live"
    const val TYPE_FRIEND_REQUEST = "friend_request"

    /**
     * Creates the channels. Idempotent, and called at app start rather than at first use: a
     * channel that only appears once the first notification arrives is a channel the user
     * cannot find in settings to turn off beforehand.
     */
    fun createChannels(context: Context) {
        val manager = NotificationManagerCompat.from(context)

        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_FRIENDS_LIVE,
                "Friends listening",
                // DEFAULT, not HIGH: this is worth a sound, not a heads-up card over whatever
                // the user is doing. Somebody putting a record on is news, not an emergency.
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "When a friend starts sharing what they are playing"
            },
        )

        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_FRIEND_REQUESTS,
                "Friend requests",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "When somebody asks to be your friend"
            },
        )
    }

    /**
     * Posts one, for the case the system will not: a message that arrives while the app is in
     * the foreground is handed to the service instead of the shade.
     *
     * @param key what makes two notifications the same one. Per host or per sender, so a
     *   repeat replaces the previous line instead of stacking — the server sends the same
     *   thing as a collapse key, so both delivery paths behave alike.
     */
    @SuppressLint("MissingPermission")
    fun post(
        context: Context,
        channelId: String,
        key: String?,
        extras: Map<String, String?>,
        title: String,
        body: String,
    ) {
        val tapIntent = Intent(context, MainActivity::class.java).apply {
            // Reuses the activity that is already there instead of stacking a second copy —
            // it is `launchMode="singleTop"`, and the new intent arrives at onNewIntent.
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            extras.forEach { (name, value) -> putExtra(name, value) }
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            // One request code per key, so two friends do not overwrite each other's tap
            // target — PendingIntents with the same code hand back the first one's extras.
            key.hashCode(),
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_friend_live)
            .setContentTitle(title)
            .setContentText(body)
            .setCategory(Notification.CATEGORY_SOCIAL)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        // areNotificationsEnabled covers the POST_NOTIFICATIONS check lint asks for — and
        // covers more, since the user can turn one channel off without revoking anything.
        NotificationManagerCompat.from(context).let { manager ->
            if (manager.areNotificationsEnabled()) {
                manager.notify(channelId + key, NOTIFICATION_ID, notification)
            }
        }
    }

    /**
     * Fixed, because the tag is what separates one notification from another. Together they
     * make the identity of a posted notification.
     */
    private const val NOTIFICATION_ID = 4201
}
