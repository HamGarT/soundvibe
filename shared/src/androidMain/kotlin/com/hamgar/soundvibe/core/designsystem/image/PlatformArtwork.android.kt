package com.hamgar.soundvibe.core.designsystem.image

import android.content.Context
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
import java.net.HttpURLConnection
import java.net.URL

actual fun ImageLoader.Builder.withPlatformArtwork(): ImageLoader.Builder = components {
    add(SongArtworkFetcher.Factory())
    // Without a Keyer for the same type there is no memory cache key, so every row that
    // scrolled off would re-open the file on the way back. The URI identifies the file and
    // the version identifies the state it is in: the pair changes when the cover is
    // replaced, which the URI alone never does.
    add(Keyer<SongArtwork> { data, _ -> "${data.songUri}@${data.version}" })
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
     * The online artwork: a YouTube thumbnail fetched over http(s).
     *
     * Read fully into memory rather than streamed into Coil's disk cache through a temp file,
     * which is what the source-based paths below do for local content: these images are a
     * few dozen kilobytes, the fetch is already on [Dispatchers.IO], and Buffer-backed
     * sources keep the fetcher free of cache-directory bookkeeping it would only get wrong.
     * Coil's own memory/disk caches still key on the URL, so each thumbnail is downloaded
     * once.
     *
     * Any failure — no network, a 404, an unreadable body — is a miss rather than an error:
     * the row falls back to the placeholder, exactly as a file with no cover would.
     */
    private fun remoteArtwork(): FetchResult? {
        val connection = runCatching {
            URL(data.songUri).openConnection() as HttpURLConnection
        }.getOrNull() ?: return null
        return try {
            connection.connectTimeout = 10_000
            connection.readTimeout = 10_000
            val bytes = connection.inputStream.use { it.readBytes() }
            if (bytes.isEmpty()) return null
            SourceFetchResult(
                source = ImageSource(
                    source = Buffer().apply { write(bytes) },
                    fileSystem = options.fileSystem,
                ),
                mimeType = null,
                dataSource = DataSource.NETWORK,
            )
        } catch (_: Exception) {
            null
        } finally {
            connection.disconnect()
        }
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
