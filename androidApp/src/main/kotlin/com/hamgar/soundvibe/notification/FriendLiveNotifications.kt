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
 * The "a friend started playing" notification: its channel, and how one is posted.
 *
 * The channel id is shared with the server, which sets `android.notification.channel_id` on
 * every message it sends. They have to agree — Android 8+ drops a notification addressed to a
 * channel that does not exist, silently, with nothing in logcat that points at the cause.
 */
object FriendLiveNotifications {

    /** Must match `push.AndroidChannelID` in soundvibe-core. */
    const val CHANNEL_ID = "friends_live"

    /** Extras the tap carries through to [MainActivity]. Named as the server's `data` keys. */
    const val EXTRA_TYPE = "type"
    const val EXTRA_HOST_ID = "host_id"

    /** The one value of [EXTRA_TYPE] this app acts on. */
    const val TYPE_FRIEND_LIVE = "friend_live"

    /**
     * Creates the channel. Idempotent, and called at app start rather than at first use:
     * a channel that only appears once the first notification arrives is a channel the user
     * cannot find in settings to turn off beforehand.
     */
    fun createChannel(context: Context) {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Friends listening",
            // DEFAULT, not HIGH: this is worth a sound, not a heads-up card over whatever the
            // user is doing. Somebody putting a record on is news, not an emergency.
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "When a friend starts sharing what they are playing"
        }
        NotificationManagerCompat.from(context).createNotificationChannel(channel)
    }

    /**
     * Posts one, for the case the system will not: a message that arrives while the app is in
     * the foreground is handed to the service instead of the shade.
     */
    @SuppressLint("MissingPermission")
    fun post(context: Context, hostId: String?, title: String, body: String) {
        val tapIntent = Intent(context, MainActivity::class.java).apply {
            // Reuses the activity that is already there instead of stacking a second copy —
            // it is `launchMode="singleTop"`, and the new intent arrives at onNewIntent.
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_TYPE, TYPE_FRIEND_LIVE)
            putExtra(EXTRA_HOST_ID, hostId)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            // One request code per host, so two friends going live do not overwrite each
            // other's tap target — PendingIntents with the same code and no FLAG_UPDATE_CURRENT
            // hand back the first one's extras.
            hostId.hashCode(),
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_friend_live)
            .setContentTitle(title)
            .setContentText(body)
            .setCategory(Notification.CATEGORY_SOCIAL)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        // areNotificationsEnabled covers the POST_NOTIFICATIONS check lint asks for — and
        // covers more, since the user can turn this channel off without revoking anything.
        //
        // The tag collapses repeats from the same friend into one line, matching the
        // collapse_key the server sends so both paths behave the same.
        NotificationManagerCompat.from(context).let { manager ->
            if (manager.areNotificationsEnabled()) {
                manager.notify(CHANNEL_ID + hostId, NOTIFICATION_ID, notification)
            }
        }
    }

    /**
     * Fixed, because the tag is what separates one friend from another. Together they make
     * the identity of a posted notification.
     */
    private const val NOTIFICATION_ID = 4201
}
