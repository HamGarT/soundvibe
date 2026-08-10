package com.hamgar.soundvibe.data.mediasource

import android.app.Activity
import android.content.IntentSender
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** What came back from the system's "may this app touch these files?" dialog. */
internal enum class ConsentResult {
    GRANTED,
    DENIED,

    /** No Activity on screen to raise a dialog from, so nothing was ever asked. */
    UNAVAILABLE,
}

/**
 * Raises the system consent dialog that Android 11+ requires before an app may modify or
 * delete media it did not create, and suspends until the user answers.
 *
 * **This object outlives the Activity it launches from, and that is the whole point.**
 * `registerForActivityResult` produces a launcher tied to one Activity instance and dies with
 * it, while the things that need consent — a repository behind a use case behind a retained
 * view model — outlive any number of Activities. Holding a launcher directly, as the deleter
 * and writer used to, meant that after a single rotation or system theme change every consent
 * request went to a launcher belonging to a destroyed Activity, and the framework threw
 * "Attempting to launch an unregistered ActivityResultLauncher".
 *
 * So the launcher is a *slot* that each new Activity fills in [attach]. Callers keep the same
 * [MediaConsentLauncher] forever and always reach whichever Activity is currently on screen.
 *
 * A request that is in flight when the Activity is recreated survives too: [pending] lives
 * here rather than in the Activity, and `ActivityResultRegistry` redelivers the answer to the
 * freshly registered launcher, which completes the same deferred the original caller is still
 * waiting on.
 */
internal class MediaConsentLauncher {

    private val mutex = Mutex()
    private var launcher: ActivityResultLauncher<IntentSenderRequest>? = null
    private var pending: CompletableDeferred<Boolean>? = null

    /**
     * Registers against [activity]. Must be called from `onCreate`, before the Activity
     * reaches STARTED, which is the deadline `registerForActivityResult` imposes.
     *
     * Called again for every Activity instance, replacing the previous launcher — the old one
     * belongs to a destroyed Activity and is already useless.
     */
    fun attach(activity: ComponentActivity) {
        launcher = activity.registerForActivityResult(
            ActivityResultContracts.StartIntentSenderForResult(),
        ) { result ->
            pending?.complete(result.resultCode == Activity.RESULT_OK)
            pending = null
        }
    }

    /**
     * Asks, and suspends until the user answers.
     *
     * **Serialised on a mutex rather than refused when one is already open.** The system shows
     * one dialog at a time either way, so the only question is what a second caller gets: a
     * turn, or an error. Refusing was worse than it looked — the "already waiting" flag was
     * cleared only by the answer arriving, so any request that ended some other way (the
     * caller's coroutine cancelled, `launch` throwing because its Activity had gone) left the
     * flag stuck raised, and *every* later edit was refused for the rest of the process. A
     * mutex cannot wedge like that: it is released on cancellation and on exceptions, by the
     * language rather than by remembering to.
     *
     * [pending] is likewise cleared in a `finally`, so no path out of here leaves it dangling.
     */
    suspend fun request(intentSender: IntentSender): ConsentResult = mutex.withLock {
        val current = launcher ?: return@withLock ConsentResult.UNAVAILABLE

        val deferred = CompletableDeferred<Boolean>()
        pending = deferred
        try {
            current.launch(IntentSenderRequest.Builder(intentSender).build())
            if (deferred.await()) ConsentResult.GRANTED else ConsentResult.DENIED
        } catch (cancellation: CancellationException) {
            // The caller went away — its own business, and not a failure to report.
            throw cancellation
        } catch (noActivity: Exception) {
            // `launch` throws when the Activity behind the launcher is already gone: attached
            // once, destroyed, and nothing attached since. Same outcome as never having had
            // one, and no reason to take the app down over it.
            ConsentResult.UNAVAILABLE
        } finally {
            pending = null
        }
    }
}
