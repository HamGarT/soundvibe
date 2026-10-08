package com.hamgar.soundvibe.core.designsystem.image

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import androidx.core.net.toUri
import coil3.ImageLoader
import coil3.decode.DataSource
import coil3.decode.ImageSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.SourceFetchResult
import coil3.key.Keyer
import coil3.request.Options
import com.hamgar.soundvibe.domain.model.SongArtwork
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okio.Buffer
import okio.buffer
import okio.source
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

actual fun ImageLoader.Builder.withPlatformArtwork(): ImageLoader.Builder = components {
    add(SongArtworkFetcher.Factory())
    // Without a Keyer for the same type there is no memory cache key, so every row that
    // scrolled off would re-open the file on the way back. The URI identifies the file and
    // the version identifies the state it is in: the pair changes when the cover is
    // replaced, which the URI alone never does.
    //
    // The suffix is a shaping revision: the fetcher now rewrites http thumbnails into
    // squares (letterbox trim — see [trimLetterboxToSquare]), and an entry cached before
    // that would come back with its bars still baked in, fetcher never asked. A new key is
    // what makes the shaped bytes, not the old ones, what every slot draws after an update.
    add(Keyer<SongArtwork> { data, _ -> "${data.songUri}@${data.version}#square" })
}

/**
 * Resolves [SongArtwork] by reading the cover out of the audio file, falling back to
 * MediaStore's album art.
 *
 * The file comes first because it is the more complete source. MediaStore's album-art table is
 * keyed on the album tag, so it holds nothing at all for a track tagged without an album — the
 * usual shape of anything a downloader wrote — even though the cover is sitting inside the
 * file. The album is still worth asking second: plenty of ripped library music carries no
 * embedded picture and has only the album entry.
 */
private class SongArtworkFetcher(
    private val data: SongArtwork,
    private val options: Options,
) : Fetcher {

    override suspend fun fetch(): FetchResult? = withContext(Dispatchers.IO) {
        // Online songs carry a thumbnail URL in songUri rather than a file: neither
        // MediaMetadataRetriever nor ContentResolver can open it, and both below would fail
        // on it. The network is the only source for it, so it is asked first and alone.
        if (data.songUri.startsWith("http")) return@withContext remoteArtwork()

        val context = options.context
        embeddedPicture(context)?.let { bytes ->
            return@withContext SourceFetchResult(
                source = ImageSource(
                    source = Buffer().apply { write(bytes) },
                    fileSystem = options.fileSystem,
                ),
                mimeType = null,
                dataSource = DataSource.DISK,
            )
        }
        albumArt(context)
    }

    /**
     * The online artwork: a YouTube thumbnail fetched over http(s), reshaped to the square
     * every slot draws it in, wrapped for Coil.
     *
     * The reshape is the whole reason this branch exists separately from a plain network
     * fetch: `hqdefault` arrives 480×360 with the video letterboxed into it, so handed to a
     * square with `ContentScale.Crop` the bars land inside the picture — the black bands the
     * mini player used to show. Bytes that will not decode pass through untouched, so the
     * loader still fails into the placeholder rather than pretending the image was fine.
     */
    private fun remoteArtwork(): FetchResult? {
        val bytes = remoteArtworkBytes(data.songUri) ?: return null
        val shaped = bytes.trimLetterboxToSquare() ?: bytes
        return SourceFetchResult(
            source = ImageSource(
                source = Buffer().apply { write(shaped) },
                fileSystem = options.fileSystem,
            ),
            mimeType = null,
            dataSource = DataSource.NETWORK,
        )
    }

    /** The file's own APIC/covr frame, or null when it has none — or cannot be read. */
    private fun embeddedPicture(context: Context): ByteArray? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, data.songUri.toUri())
            retriever.embeddedPicture
        } catch (_: Exception) {
            // A file that has been deleted or that the retriever cannot parse is a miss, not a
            // crash: the album fallback still gets its turn, and the placeholder after that.
            null
        } finally {
            // release() rather than close(): the AutoCloseable overload only exists from API 29.
            runCatching { retriever.release() }
        }
    }

    private fun albumArt(context: Context): FetchResult? {
        val uri = data.albumArtUri?.toUri() ?: return null
        val stream = runCatching { context.contentResolver.openInputStream(uri) }
            .getOrNull() ?: return null
        return SourceFetchResult(
            source = ImageSource(
                source = stream.source().buffer(),
                fileSystem = options.fileSystem,
            ),
            mimeType = null,
            dataSource = DataSource.DISK,
        )
    }

    class Factory : Fetcher.Factory<SongArtwork> {
        override fun create(
            data: SongArtwork,
            options: Options,
            imageLoader: ImageLoader,
        ): Fetcher = SongArtworkFetcher(data, options)
    }
}

/**
 * The bytes behind an artwork URL, fetched over http(s) — the only source an online song
 * has, since neither ContentResolver nor MediaMetadataRetriever can open a network URI.
 *
 * Read fully into memory rather than streamed into a cache through a temp file: these
 * images are a few dozen kilobytes, the fetch belongs on [Dispatchers.IO] (both callers
 * arrange that), and bytes are what both sides want — Coil gets them in a Buffer, the Rive
 * deck hands them to its decoder. Coil's own caches still key on the URL, so a thumbnail
 * drawn by both is downloaded once through it.
 *
 * Any failure — no network, a 404, an empty or unreadable body — is a miss rather than an
 * error: the caller falls back to the placeholder (or the next URI), exactly as it would
 * for a file with no cover.
 */
internal fun remoteArtworkBytes(url: String): ByteArray? {
    val connection = runCatching { URL(url).openConnection() as HttpURLConnection }.getOrNull()
        ?: return null
    return try {
        connection.connectTimeout = 10_000
        connection.readTimeout = 10_000
        val bytes = connection.inputStream.use { it.readBytes() }
        bytes.takeIf { it.isNotEmpty() }
    } catch (_: Exception) {
        null
    } finally {
        connection.disconnect()
    }
}

/**
 * The image as square bytes ready for a square slot — bars gone, nothing re-encoded unless
 * something actually had to change.
 *
 * An already square image (the covers a music catalogue returns) hands back the original
 * bytes: no decode-to-encode round trip for art that arrived fine. A landscape one has its
 * letterbox bars trimmed and the picture centred into the square; a portrait one just
 * centres. Undecodable bytes return null, and the caller passes the originals through so
 * the image loader fails into its placeholder exactly as it did before this existed.
 */
internal fun ByteArray.trimLetterboxToSquare(): ByteArray? {
    val bitmap = BitmapFactory.decodeByteArray(this, 0, size) ?: return null
    if (bitmap.width == bitmap.height) return this
    val square = bitmap.trimLetterboxToSquare()
    return ByteArrayOutputStream().use { out ->
        square.compress(Bitmap.CompressFormat.JPEG, 92, out)
        out.toByteArray()
    }
}

/**
 * The image centred-cropped to the square a thumbnail slot draws, with the letterbox bars
 * YouTube bakes into its 480×360 stills trimmed off a landscape image first.
 *
 * Square images are returned as they arrived — the same instance, so callers that only
 * needed them shaped can tell nothing happened. Anything not square loses its uniform dark
 * rows (top and bottom only: that is where a letterbox puts them) and is then centre-cropped,
 * which is the same crop `ContentScale.Crop` would have taken, minus the bands.
 *
 * Shared by the image loader (every list row, the mini player) and the Rive deck's label,
 * so one picture reads identically wherever it is shown.
 */
internal fun Bitmap.trimLetterboxToSquare(): Bitmap {
    val trimmed = if (width > height) trimDarkRows() else this
    val side = minOf(trimmed.width, trimmed.height)
    if (side == trimmed.width && side == trimmed.height) return trimmed
    return Bitmap.createBitmap(
        trimmed,
        (trimmed.width - side) / 2,
        (trimmed.height - side) / 2,
        side,
        side,
    )
}

/**
 * Crops the uniform dark rows off the top and bottom of a landscape image — the letterbox
 * bars YouTube bakes into its thumbnails — stopping at the first row that carries colour.
 *
 * Each side gives up at most a fifth of the height, so even a photograph that is dark nearly
 * everywhere loses only the edge the square crop would have taken anyway.
 */
internal fun Bitmap.trimDarkRows(): Bitmap {
    val row = IntArray(width)
    // A channel value under this counts as letterbox black rather than dark content.
    val black = 40
    fun rowIsDark(y: Int): Boolean {
        getPixels(row, 0, width, 0, y, width, 1)
        for (pixel in row) {
            // The packed pixel is 0xAARRGGBB, and an opaque pixel carries 0xFF in the sign
            // bit — negative for every colour going — so comparing the int itself would call
            // even white letterbox black. The channels come out one at a time instead.
            val channelMax = maxOf(pixel and 0xFF, (pixel shr 8) and 0xFF, (pixel shr 16) and 0xFF)
            if (channelMax > black) return false
        }
        return true
    }

    val maxTrim = height / 5
    var top = 0
    while (top < maxTrim && rowIsDark(top)) top++
    var bottom = height - 1
    while (bottom > height - 1 - maxTrim && rowIsDark(bottom)) bottom--
    if (top == 0 && bottom == height - 1) return this
    return Bitmap.createBitmap(this, 0, top, width, bottom - top + 1)
}
