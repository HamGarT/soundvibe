package com.hamgar.soundvibe.data.mediasource

import android.content.Context
import android.os.Build
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.core.net.toUri
import com.hamgar.soundvibe.domain.model.AudioFormat
import com.hamgar.soundvibe.domain.model.MetadataWriteResult
import com.hamgar.soundvibe.domain.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jaudiotagger.audio.AudioFileIO
import org.jaudiotagger.tag.FieldKey
import java.io.File
import java.util.logging.Level
import java.util.logging.Logger

/**
 * Rewrites the tags **inside the audio file**.
 *
 * The obvious implementation — `ContentResolver.update` on the MediaStore row — does not work
 * and cannot be made to. `MediaStore.Audio.Media.EXTERNAL_CONTENT_URI` is a SQL view whose
 * `ARTIST` and `ALBUM` columns are projections of joined tables, and from Android 11
 * MediaProvider only mutates a fixed allow-list of columns that does not include `TITLE`,
 * `ARTIST` or `ALBUM`. It does not even throw: the update returns 0 rows and the edit silently
 * vanishes. So the tags have to be written into the bytes, and MediaStore re-indexes from
 * there.
 *
 * Scoped storage means the file has no path this app may open directly, and JAudiotagger works
 * on [File]s rather than descriptors, so each save is a round trip: copy out to the cache, tag
 * the copy, stream it back over the original. That costs the track's size in temporary disk
 * space and two passes over it — acceptable for a deliberate, one-track-at-a-time edit, and
 * the reason this is not offered as a bulk operation.
 *
 * Lives for the process, on the application [context]. Only the consent dialog needs an
 * Activity, and that is reached through [MediaConsentLauncher], which each Activity refreshes
 * in `onCreate` — see [attach].
 */
actual class MediaMetadataWriter(private val context: Context) {

    private val consent = MediaConsentLauncher()

    /** Hands the current Activity to the consent launcher. Call from `onCreate`. */
    fun attach(activity: ComponentActivity) = consent.attach(activity)

    init {
        // JAudiotagger logs every frame it parses at INFO, which buries logcat on a first
        // read. Nothing here reads its logger, so it is turned off rather than filtered.
        Logger.getLogger("org.jaudiotagger").level = Level.OFF
    }

    actual suspend fun write(
        song: Song,
        title: String,
        artist: String,
        album: String,
    ): MetadataWriteResult {
        val extension = song.format.tagExtension
            ?: return MetadataWriteResult.Failed(
                "Editing tags in ${song.format.label} files isn't supported.",
            )

        val uri = song.uri.toUri()

        // From Android 11 the app cannot modify media it did not create. The system asks, and
        // a yes grants write access to that specific item for the rest of the process.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val request = MediaStore.createWriteRequest(context.contentResolver, listOf(uri))
            when (consent.request(request.intentSender)) {
                ConsentResult.GRANTED -> Unit
                ConsentResult.DENIED -> return MetadataWriteResult.Declined
                ConsentResult.UNAVAILABLE -> return MetadataWriteResult.Failed(
                    "Soundvibe needs to be on screen to ask for permission.",
                )
            }
        }

        return withContext(Dispatchers.IO) {
            val scratch = File.createTempFile("tagedit", ".$extension", context.cacheDir)
            try {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    scratch.outputStream().use(input::copyTo)
                } ?: return@withContext MetadataWriteResult.Failed("Could not open the file.")

                val audioFile = AudioFileIO.read(scratch)
                // getTagOrCreateAndSetDefault, not getTag: a file with no tag block at all
                // returns null and every setField below would then fail on it.
                val tag = audioFile.tagOrCreateAndSetDefault
                tag.setField(FieldKey.TITLE, title)
                tag.setField(FieldKey.ARTIST, artist)
                tag.setField(FieldKey.ALBUM, album)
                AudioFileIO.write(audioFile)

                // "rwt" truncates first. Without it a re-tagged file that came out shorter
                // than the original would leave the tail of the old one behind, which for
                // audio means a burst of noise at the end of the track.
                context.contentResolver.openOutputStream(uri, "rwt")?.use { output ->
                    scratch.inputStream().use { it.copyTo(output) }
                } ?: return@withContext MetadataWriteResult.Failed(
                    "Could not write back to the file.",
                )

                // MediaProvider re-indexes a file it owns when a writable descriptor is
                // closed, so the media database catches up on its own from here.
                MetadataWriteResult.Success(
                    song.copy(title = title, artist = artist, album = album),
                )
            } catch (e: Exception) {
                // JAudiotagger throws a family of checked exceptions for unreadable headers,
                // unsupported variants and IO. They all mean the same thing to the caller, and
                // the message is the only part worth surfacing.
                MetadataWriteResult.Failed(e.message ?: e::class.java.simpleName)
            } finally {
                scratch.delete()
            }
        }
    }
}

/**
 * The file extension to hand JAudiotagger, or null where it cannot write that container.
 *
 * The extension is what selects its reader, and the content URI has none — so it comes from
 * the format the scanner already recorded rather than from the path.
 *
 * Raw AAC has no standard tag block and JAudiotagger will not write one, so it is refused
 * up front rather than after copying the whole file out to the cache.
 */
private val AudioFormat.tagExtension: String?
    get() = when (this) {
        AudioFormat.MP3 -> "mp3"
        AudioFormat.FLAC -> "flac"
        AudioFormat.M4A -> "m4a"
        AudioFormat.WAV -> "wav"
        AudioFormat.AAC, AudioFormat.OTHER -> null
    }
