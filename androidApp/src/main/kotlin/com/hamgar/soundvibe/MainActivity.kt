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
import com.hamgar.soundvibe.core.permissions.PermissionController
import com.hamgar.soundvibe.data.mediasource.MediaFileDeleter
import com.hamgar.soundvibe.service.PlaybackService
import org.koin.core.context.loadKoinModules
import org.koin.dsl.module

class MainActivity : ComponentActivity() {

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

        // Both of these register an activity-result launcher, which must happen before this
        // activity reaches STARTED — so they are built here and handed to Koin rather than
        // resolved as static dependencies. MediaFileDeleter needs an Activity at all because
        // deleting media the app does not own goes through a system consent dialog.
        val permissionController = PermissionController(this)
        val mediaFileDeleter = MediaFileDeleter(this)
        loadKoinModules(
            module {
                single { permissionController }
                single { mediaFileDeleter }
            },
        )

        requestNotificationPermissionIfNeeded()
        startPlaybackService()

        setContent {
            App()
        }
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
