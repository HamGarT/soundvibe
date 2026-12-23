package com.hamgar.soundvibe.core.permissions

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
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

    /** Current Activity, kept so [isAudioLibraryAccessPermanentlyDenied] can ask it about the
     *  rationale; cleared of any Activity that has been replaced. */
    private var activity: ComponentActivity? = null
    private var launcher: ActivityResultLauncher<String>? = null
    private var pendingResult: CompletableDeferred<Boolean>? = null

    /**
     * Whether the dialog has ever been shown. `shouldShowRequestPermissionRationale` is false
     * both for "never asked" and for "permanently denied", and this is what tells them apart:
     * the OS cannot be asked afterward, so only a request we know we made can be permanently
     * denied.
     */
    private var hasRequested = false

    /**
     * Registers against [activity]. Must be called from `onCreate`, before the Activity
     * reaches STARTED, and again for every Activity instance — the previous launcher belongs
     * to a destroyed Activity and is already useless.
     */
    fun attach(activity: ComponentActivity) {
        this.activity = activity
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

        hasRequested = true
        val deferred = CompletableDeferred<Boolean>()
        pendingResult = deferred
        current.launch(permission)

        return if (deferred.await()) PermissionStatus.Granted else PermissionStatus.Denied
    }

    actual fun isAudioLibraryAccessPermanentlyDenied(): Boolean {
        // Before the first prompt, or with access held, the OS is not withholding anything.
        if (!hasRequested || hasAudioLibraryAccess()) return false
        // No rationale available on flag, or the OS has nothing to show: once asked and still
        // refused, a missing rationale is exactly "will not prompt again".
        return activity?.shouldShowRequestPermissionRationale(permission) != true
    }

    actual fun openAppSettings() {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
