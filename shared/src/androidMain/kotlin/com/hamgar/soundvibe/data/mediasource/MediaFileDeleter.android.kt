package com.hamgar.soundvibe.data.mediasource

import android.app.Activity
import android.os.Build
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.net.toUri
import com.hamgar.soundvibe.domain.model.Song
import kotlinx.coroutines.CompletableDeferred

/**
 * Must be constructed before [activity] reaches STARTED — same constraint as
 * `PermissionController`, because [ComponentActivity.registerForActivityResult] requires its
 * launcher to be registered by then.
 */
actual class MediaFileDeleter(private val activity: ComponentActivity) {

    private var pendingConsent: CompletableDeferred<Boolean>? = null

    private val consentLauncher = activity.registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        pendingConsent?.complete(result.resultCode == Activity.RESULT_OK)
        pendingConsent = null
    }

    actual suspend fun delete(song: Song): Boolean {
        val uri = song.uri.toUri()

        // From Android 11 the app cannot delete media it did not create, and attempting it
        // throws rather than returning a count. createDeleteRequest hands the job to the
        // system, which asks the user and performs the delete itself — so this path is the
        // rule on R+, not a fallback after a failure.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val request = MediaStore.createDeleteRequest(activity.contentResolver, listOf(uri))
            val consent = CompletableDeferred<Boolean>()
            pendingConsent = consent
            consentLauncher.launch(IntentSenderRequest.Builder(request.intentSender).build())
            return consent.await()
        }

        // Below R, WRITE_EXTERNAL_STORAGE is enough and the delete is direct.
        return runCatching { activity.contentResolver.delete(uri, null, null) > 0 }
            .getOrDefault(false)
    }
}
