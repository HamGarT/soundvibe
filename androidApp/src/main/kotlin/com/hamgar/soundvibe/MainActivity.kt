package com.hamgar.soundvibe

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.hamgar.soundvibe.core.background.BackgroundImagePicker
import com.hamgar.soundvibe.core.navigation.PendingDeepLink
import com.hamgar.soundvibe.core.navigation.Route
import com.hamgar.soundvibe.core.permissions.PermissionController
import com.hamgar.soundvibe.data.mediasource.MediaFileDeleter
import com.hamgar.soundvibe.core.artwork.CoverImagePicker
import com.hamgar.soundvibe.data.mediasource.MediaMetadataWriter
import com.hamgar.soundvibe.notification.PushNotifications
import com.hamgar.soundvibe.service.PlaybackService
import org.koin.android.ext.android.inject

class MainActivity : ComponentActivity() {

    private val permissionController: PermissionController by inject()
    private val mediaFileDeleter: MediaFileDeleter by inject()
    private val mediaMetadataWriter: MediaMetadataWriter by inject()
    private val backgroundImagePicker: BackgroundImagePicker by inject()
    private val coverImagePicker: CoverImagePicker by inject()
    private val pendingDeepLink: PendingDeepLink by inject()

    /**
     * Android 13+ will not show *any* notification without this, media controls included, so
     * playback would keep running with nothing in the shade. Asked for silently and never
     * retried: a denial costs the notification, not playback, so nagging is not warranted.
     */
    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        /*
         * All four raise a system dialog — a permission prompt, or the consent Android 11+
         * demands before an app may touch media it did not create — and each therefore has an
         * activity-result launcher to register, which must happen before this activity reaches
         * STARTED.
         *
         * They are process singletons that get *re-attached* here, not built here. Building
         * them per Activity and publishing them to Koin meant a retained view model went on
         * holding the one from the previous Activity, so after any rotation or system theme
         * change every dialog was launched from a dead Activity and the framework threw
         * "Attempting to launch an unregistered ActivityResultLauncher". Re-attaching keeps one
         * long-lived object that always points at whichever Activity is currently on screen.
         */
        permissionController.attach(this)
        mediaFileDeleter.attach(this)
        mediaMetadataWriter.attach(this)
        backgroundImagePicker.attach(this)
        coverImagePicker.attach(this)

        requestNotificationPermissionIfNeeded()
        startPlaybackService()
        // Before setContent, so a cold start opened from a notification composes straight
        // into the right screen instead of showing Home for a frame first.
        routeNotificationTap(intent)

        setContent {
            App()
        }
    }

    /**
     * A tap that arrived while this activity was already on screen.
     *
     * `launchMode="singleTop"` means the system reuses this instance and delivers the intent
     * here rather than building a second activity, so this is the only place the tap shows up
     * in that case.
     */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Kept as the activity's current intent, so anything that re-reads it later — a
        // recreation on rotation — sees the one that actually brought the user here.
        setIntent(intent)
        routeNotificationTap(intent)
    }

    /**
     * Turns a notification tap into a destination.
     *
     * Both kinds land on Friends, which is where the answer to each one lives: the friend who
     * started playing is listed there with a Tune in button, and a pending request is
     * accepted there. For the live one that is also a deliberate stop short of joining the
     * audio — tuning in spends data and interrupts whatever is playing, and a tap on a
     * notification is not a reliable way to say yes to that.
     */
    private fun routeNotificationTap(intent: Intent?) {
        val type = intent?.getStringExtra(PushNotifications.EXTRA_TYPE) ?: return
        val known = type == PushNotifications.TYPE_FRIEND_LIVE ||
            type == PushNotifications.TYPE_FRIEND_REQUEST
        if (!known) return

        pendingDeepLink.offer(Route.Friends)

        // Cleared so the destination is offered once. Without this a rotation re-reads the
        // same extras and yanks the user back to Friends from wherever they had gone.
        intent.removeExtra(PushNotifications.EXTRA_TYPE)
        intent.removeExtra(PushNotifications.EXTRA_HOST_ID)
        intent.removeExtra(PushNotifications.EXTRA_FROM_ID)
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (!granted) notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    /**
     * Brings the session up so the system can find it.
     *
     * A plain `startService`, not `startForegroundService`: nothing is playing yet, and a
     * foreground start that does not post its notification within five seconds is killed with
     * an ANR. Media3 promotes the service to the foreground itself the moment playback
     * actually begins, which is the point at which the exemption is needed and the
     * notification has something to show.
     *
     * Started from `onCreate` — a background start would be blocked outright on Android 12+.
     */
    private fun startPlaybackService() {
        startService(Intent(this, PlaybackService::class.java))
    }
}
