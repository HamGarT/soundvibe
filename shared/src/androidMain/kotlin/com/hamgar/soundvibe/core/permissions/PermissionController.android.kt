package com.hamgar.soundvibe.core.permissions

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CompletableDeferred

/**
 * Lives for the process, on the application [context]. Checking the permission needs nothing
 * more than that; only the *request* dialog needs an Activity.
 *
 * That Activity arrives through [attach] rather than through the constructor, because a
 * launcher from `registerForActivityResult` dies with the Activity that made it while this
 * object is injected into things that outlive Activities — see [com.hamgar.soundvibe.data.mediasource.MediaConsentLauncher],
 * which explains the same problem at length and is where it was first found.
 */
actual class PermissionController(private val context: Context) {

    private val permission =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

    private var launcher: ActivityResultLauncher<String>? = null
    private var pendingResult: CompletableDeferred<Boolean>? = null

    /**
     * Registers against [activity]. Must be called from `onCreate`, before the Activity
     * reaches STARTED, and again for every Activity instance — the previous launcher belongs
     * to a destroyed Activity and is already useless.
     */
    fun attach(activity: ComponentActivity) {
        launcher = activity.registerForActivityResult(
            ActivityResultContracts.RequestPermission(),
        ) { granted ->
            pendingResult?.complete(granted)
            pendingResult = null
        }
    }

    actual fun hasAudioLibraryAccess(): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    actual suspend fun requestAudioLibraryAccess(): PermissionStatus {
        if (hasAudioLibraryAccess()) return PermissionStatus.Granted

        // Nothing on screen to ask from, or a request already open. Reported as a denial
        // because that is what the caller does about it either way: carry on without the
        // library and let the user try again.
        val current = launcher ?: return PermissionStatus.Denied
        if (pendingResult != null) return PermissionStatus.Denied

        val deferred = CompletableDeferred<Boolean>()
        pendingResult = deferred
        current.launch(permission)

        return if (deferred.await()) PermissionStatus.Granted else PermissionStatus.Denied
    }
}
