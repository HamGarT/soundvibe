package com.hamgar.soundvibe.core.permissions

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CompletableDeferred

/**
 * Must be constructed before [activity] reaches STARTED (i.e. in onCreate, before
 * setContent) — that's when [ComponentActivity.registerForActivityResult] requires
 * its launcher to be registered.
 */
actual class PermissionController(private val activity: ComponentActivity) {

    private val permission =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

    private var pendingResult: CompletableDeferred<Boolean>? = null

    private val launcher = activity.registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        pendingResult?.complete(granted)
        pendingResult = null
    }

    actual fun hasAudioLibraryAccess(): Boolean =
        ContextCompat.checkSelfPermission(activity, permission) == PackageManager.PERMISSION_GRANTED

    actual suspend fun requestAudioLibraryAccess(): PermissionStatus {
        if (hasAudioLibraryAccess()) return PermissionStatus.Granted

        val deferred = CompletableDeferred<Boolean>()
        pendingResult = deferred
        launcher.launch(permission)

        return if (deferred.await()) PermissionStatus.Granted else PermissionStatus.Denied
    }
}
