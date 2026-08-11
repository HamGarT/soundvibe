package com.hamgar.soundvibe.core.background

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Where the copies live, under the app's private files directory. */
private const val BackgroundDirName = "backgrounds"

/** Re-encode quality. JPEG because a photographic background gains nothing from PNG and
 *  costs several times the bytes. */
private const val JpegQuality = 90

/**
 * Lives for the process on the application [context]; the Activity arrives through [attach].
 *
 * Uses the system photo picker rather than `ACTION_OPEN_DOCUMENT`, so no storage permission
 * is involved at all — the user hands over one image and the app never sees the library.
 */
actual class BackgroundImagePicker(private val context: Context) {

    private var launcher: ActivityResultLauncher<PickVisualMediaRequest>? = null
    private var pending: CompletableDeferred<Uri?>? = null

    /** Registers against [activity]. Must be called from `onCreate`, before STARTED, and for
     *  every Activity instance — see MainActivity. */
    fun attach(activity: ComponentActivity) {
        launcher = activity.registerForActivityResult(
            ActivityResultContracts.PickVisualMedia(),
        ) { uri ->
            pending?.complete(uri)
            pending = null
        }
    }

    actual suspend fun pickAndStore(): String? {
        // Nothing on screen to pick from, or a picker already open.
        val current = launcher ?: return null
        if (pending != null) return null

        val deferred = CompletableDeferred<Uri?>()
        pending = deferred
        current.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
        )

        val uri = deferred.await() ?: return null
        return withContext(Dispatchers.IO) { store(uri) }
    }

    actual fun discard(path: String) {
        runCatching { File(path).delete() }
    }

    /**
     * Decodes [uri] downscaled, re-encodes it into app storage, and returns the path.
     *
     * Two passes over the stream: the first with `inJustDecodeBounds` to learn the size
     * without allocating the bitmap, the second with the sample size that decision produces.
     * Decoding at full resolution first and scaling afterwards would allocate the very
     * bitmap this is trying to avoid.
     */
    private fun store(uri: Uri): String? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        // In bounds mode `decodeStream` returns null *on success* — the size comes back on
        // the options object instead. So the stream is what gets null-checked here, and
        // whether the decode worked is judged by the dimensions it filled in.
        val boundsStream = context.contentResolver.openInputStream(uri) ?: return null
        boundsStream.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSizeFor(bounds.outWidth, bounds.outHeight)
        }
        val bitmap = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, options)
        } ?: return null

        val directory = File(context.filesDir, BackgroundDirName).apply { mkdirs() }
        // Timestamped rather than a fixed name: Coil keys its memory and disk caches on the
        // model, so overwriting one path would go on showing the previous image until the
        // cache happened to evict it.
        val destination = File(directory, "bg_${System.currentTimeMillis()}.jpg")
        destination.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, JpegQuality, it) }
        bitmap.recycle()

        destination.absolutePath
    }.getOrNull()

    /**
     * The largest power-of-two divisor that still leaves the longest edge at or above
     * [MaxBackgroundEdgePx] — what `BitmapFactory` accepts, and it rounds down to a power of
     * two anyway.
     */
    private fun sampleSizeFor(width: Int, height: Int): Int {
        var sample = 1
        var longest = maxOf(width, height)
        while (longest / 2 >= MaxBackgroundEdgePx) {
            longest /= 2
            sample *= 2
        }
        return sample
    }
}
