package com.hamgar.soundvibe.data.mediasource

import android.content.Context
import android.os.Build
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.core.net.toUri
import com.hamgar.soundvibe.domain.model.Song

/**
 * Lives for the process, on the application [context]. Only the consent dialog needs an
 * Activity, and that is reached through [MediaConsentLauncher], which each Activity refreshes
 * in `onCreate` — see [attach].
 */
actual class MediaFileDeleter(private val context: Context) {

    private val consent = MediaConsentLauncher()

    /** Hands the current Activity to the consent launcher. Call from `onCreate`. */
    fun attach(activity: ComponentActivity) = consent.attach(activity)

    actual suspend fun delete(songs: List<Song>): List<Song> {
        if (songs.isEmpty()) return emptyList()

        // From Android 11 the app cannot delete media it did not create, and attempting it
        // throws rather than returning a count. createDeleteRequest hands the job to the
        // system, which asks the user and performs the delete itself — so this path is the
        // rule on R+, not a fallback after a failure.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            // One request for the whole batch: the system lists the tracks and takes a single
            // yes or no, so the result is all-or-nothing rather than per file.
            val request = MediaStore.createDeleteRequest(
                context.contentResolver,
                songs.map { it.uri.toUri() },
            )
            // Anything other than a yes leaves the library alone — a refusal, a second batch
            // launched while one is still open, and "no Activity on screen to ask from" all
            // mean the same thing to the caller.
            return if (consent.request(request.intentSender) == ConsentResult.GRANTED) {
                songs
            } else {
                emptyList()
            }
        }

        // Below R, WRITE_EXTERNAL_STORAGE is enough and the deletes are direct — so here the
        // result really can be partial, and only the files that went are reported.
        return songs.filter { song ->
            runCatching { context.contentResolver.delete(song.uri.toUri(), null, null) > 0 }
                .getOrDefault(false)
        }
    }
}
