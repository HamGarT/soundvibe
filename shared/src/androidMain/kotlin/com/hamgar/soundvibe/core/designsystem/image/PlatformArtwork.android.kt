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
