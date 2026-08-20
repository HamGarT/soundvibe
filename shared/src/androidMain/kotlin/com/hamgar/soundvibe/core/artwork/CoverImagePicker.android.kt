package com.hamgar.soundvibe.core.artwork

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Re-encode quality. JPEG at 85 is where cover art stops paying for itself in size. */
private const val JpegQuality = 85

/**
 * Lives for the process on the application [context]; the Activity arrives through [attach].
 *
 * The system photo picker, so no storage permission is involved: the user hands over one
 * image and the app never gets to see the gallery.
 */
actual class CoverImagePicker(private val context: Context) {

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

    actual suspend fun pickAsJpeg(): ByteArray? {
        // Nothing on screen to pick from, or a picker already open.
        val current = launcher ?: return null
        if (pending != null) return null

        val deferred = CompletableDeferred<Uri?>()
        pending = deferred
        current.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
        )

        val uri = deferred.await() ?: return null
        return withContext(Dispatchers.IO) { encode(uri) }
    }

    /**
     * Decodes [uri] downscaled and re-encodes it as JPEG.
     *
     * Two passes over the stream: the first with `inJustDecodeBounds` to learn the size
     * without allocating anything, the second at the sample size that decision produces.
     * Decoding at full resolution and scaling afterwards would allocate the very bitmap this
     * is avoiding — and here that bitmap is on its way into an audio file.
     */
    private fun encode(uri: Uri): ByteArray? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        // In bounds mode `decodeStream` returns null *on success* and reports the size on the
        // options object, so it is the stream that gets null-checked and the dimensions that
        // say whether the decode worked.
        val boundsStream = context.contentResolver.openInputStream(uri) ?: return null
        boundsStream.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSizeFor(bounds.outWidth, bounds.outHeight)
        }
        val decoded = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, options)
        } ?: return null

        // inSampleSize only halves, so what comes back is somewhere between the target and
        // twice it. The exact scale is worth the second pass here: covers are square-ish and
        // an off-by-a-bit edge is visible against the grid of a library screen.
        val scaled = scaleToFit(decoded)
        val bytes = ByteArrayOutputStream().use { out ->
            scaled.compress(Bitmap.CompressFormat.JPEG, JpegQuality, out)
            out.toByteArray()
        }
        if (scaled !== decoded) scaled.recycle()
        decoded.recycle()
        bytes
    }.getOrNull()

    private fun scaleToFit(bitmap: Bitmap): Bitmap {
        val longest = maxOf(bitmap.width, bitmap.height)
        if (longest <= MaxCoverEdgePx) return bitmap
        val ratio = MaxCoverEdgePx.toFloat() / longest
        return Bitmap.createScaledBitmap(
            bitmap,
            (bitmap.width * ratio).toInt().coerceAtLeast(1),
            (bitmap.height * ratio).toInt().coerceAtLeast(1),
            true,
        )
    }

    /**
     * The largest power-of-two divisor that still leaves the longest edge at or above
     * [MaxCoverEdgePx] — what `BitmapFactory` accepts, and it rounds down to a power of two
     * anyway.
     */
    private fun sampleSizeFor(width: Int, height: Int): Int {
        var sample = 1
        var longest = maxOf(width, height)
        while (longest / 2 >= MaxCoverEdgePx) {
            longest /= 2
            sample *= 2
        }
        return sample
    }
}
