package com.hamgar.soundvibe.data.mediasource

import android.content.Context
import android.os.Build
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.core.net.toUri
import com.hamgar.soundvibe.core.common.logDebug
import com.hamgar.soundvibe.domain.model.AlbumWriteResult
import com.hamgar.soundvibe.domain.model.AudioFormat
import com.hamgar.soundvibe.domain.model.MetadataWriteResult
import com.hamgar.soundvibe.domain.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jaudiotagger.audio.AudioFile
import org.jaudiotagger.audio.AudioFileIO
import org.jaudiotagger.audio.mp4.Mp4AudioHeader
import org.jaudiotagger.audio.mp4.Mp4TagReader
import org.jaudiotagger.tag.FieldKey
import org.jaudiotagger.tag.TagOptionSingleton
import org.jaudiotagger.tag.images.ArtworkFactory
import org.jaudiotagger.tag.reference.PictureTypes
import java.io.File
import java.io.RandomAccessFile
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

    private companion object {
        const val LOG = "[soundvibe-tags]"
    }

    /** Hands the current Activity to the consent launcher. Call from `onCreate`. */
    fun attach(activity: ComponentActivity) = consent.attach(activity)

    init {
        // JAudiotagger logs every frame it parses at INFO, which buries logcat on a first
        // read. Nothing here reads its logger, so it is turned off rather than filtered.
        Logger.getLogger("org.jaudiotagger").level = Level.OFF

        // Not cosmetic, and not optional once artwork is involved: ArtworkFactory reads this
        // flag, and with it false it builds a StandardArtwork, which decodes through
        // javax.imageio — a package that does not exist on Android. The first cover written
        // would die with NoClassDefFoundError. True selects AndroidArtwork, which decodes
        // with BitmapFactory.
        TagOptionSingleton.getInstance().isAndroid = true
    }

    actual suspend fun write(
        song: Song,
        title: String,
        artist: String,
        album: String,
        cover: ByteArray?,
    ): MetadataWriteResult = applyTags(
        song = song,
        title = title,
        artist = artist,
        album = album,
        cover = cover,
        askForConsent = true,
    )

    actual suspend fun writeAlbumInfo(
        songs: List<Song>,
        album: String?,
        cover: ByteArray?,
    ): AlbumWriteResult {
        if (songs.isEmpty()) return AlbumWriteResult.Failed("This album has no tracks.")
        if (album == null && cover == null) return AlbumWriteResult.Success(songs)

        // One dialog for the whole album. `createWriteRequest` takes the full set of items and
        // the grant covers every one of them, which is the entire reason this exists instead
        // of a loop over `write` — twelve consent prompts in a row is not a feature.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val request = MediaStore.createWriteRequest(
                context.contentResolver,
                songs.map { it.uri.toUri() },
            )
            // Main thread, like the single-file path: the launcher hands the intent to the
            // Activity, and this is called from wherever the caller happens to be.
            val answer = withContext(Dispatchers.Main) { consent.request(request.intentSender) }
            when (answer) {
                ConsentResult.GRANTED -> Unit
                ConsentResult.DENIED -> return AlbumWriteResult.Declined
                ConsentResult.UNAVAILABLE -> return AlbumWriteResult.Failed(
                    "Soundvibe needs to be on screen to ask for permission.",
                )
            }
        }

        val written = mutableListOf<Song>()
        var failedCount = 0
        var firstFailure: String? = null

        // Each track on its own, and one refusal does not stop the album: a single track in a
        // container whose tags cannot be written is common, and no reason to leave the other
        // eleven untouched.
        for (song in songs) {
            when (
                val result = applyTags(
                    song = song,
                    title = null,
                    artist = null,
                    album = album,
                    cover = cover,
                    // Already granted above, for every URI in this set.
                    askForConsent = false,
                )
            ) {
                is MetadataWriteResult.Success -> written += result.song
                is MetadataWriteResult.Failed -> {
                    failedCount++
                    if (firstFailure == null) firstFailure = result.reason
                }
                // Neither can arrive from this call — consent is not asked here, and this is
                // the Android implementation — but they are outcomes, not surprises.
                MetadataWriteResult.Declined -> return AlbumWriteResult.Declined
                MetadataWriteResult.Unsupported -> return AlbumWriteResult.Unsupported
            }
        }

        return when {
            failedCount == 0 -> AlbumWriteResult.Success(written)
            written.isEmpty() -> AlbumWriteResult.Failed(
                firstFailure ?: "None of the tracks could be updated.",
            )
            else -> AlbumWriteResult.Partial(
                songs = written,
                failedCount = failedCount,
                reason = firstFailure ?: "Some tracks could not be updated.",
            )
        }
    }

    /**
     * The one place a file is actually rewritten.
     *
     * A null [title], [artist] or [album] leaves that field alone, which is what an album-wide
     * edit needs: it has an album name to impose and nothing to say about anybody's track
     * titles. [askForConsent] is false when the caller already holds a grant covering this URI
     * as part of a set.
     */
    private suspend fun applyTags(
        song: Song,
        title: String?,
        artist: String?,
        album: String?,
        cover: ByteArray?,
        askForConsent: Boolean,
    ): MetadataWriteResult {
        val uri = song.uri.toUri()

        return withContext(Dispatchers.IO) {
            // No extension worth the name yet: which one this copy should carry is the
            // question the bytes answer below, and the answer is often not the one the file
            // arrived with.
            val scratch = File.createTempFile("tagedit", ".tmp", context.cacheDir)
            // The same copy under the extension the sniff settled on, once it has run.
            var working = scratch
            try {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    scratch.outputStream().use(input::copyTo)
                } ?: return@withContext MetadataWriteResult.Failed("Could not open the file.")

                // What MediaStore called the file and what is actually inside it are two
                // different claims, and only the second one picks a working reader — or
                // decides that nothing can be written at all. Refusing on the name instead
                // is what turned a perfectly taggable file into "Editing tags in OTHER
                // files isn't supported", and it cost a copy of the track to find out
                // otherwise, which is the price of this being decided here rather than up
                // front. For a deliberate, one-track edit that is a fair trade.
                val content = sniffAudio(scratch)
                if (content.format != song.format) {
                    logDebug(LOG, "${song.uri} is indexed as ${song.format.label} but holds ${content.format.label}")
                }
                if (content.format.tagExtension == null) {
                    // The refusal is a return, not a throw, so nothing else would record
                    // why. Without the bytes that led to it there is no way to tell an
                    // unsupported container from one this sniff simply does not know yet.
                    logDebug(LOG, "refusing ${song.uri}: ${describeHead(scratch, content.contentOffset)}")
                    return@withContext MetadataWriteResult.Failed(
                        when (content.format) {
                            // Raw AAC really has nowhere to put a tag; the rest is whatever
                            // the sniff could not place.
                            AudioFormat.AAC -> "AAC files have no tag block to write to."
                            else -> "The contents of this file aren't a format whose tags can be edited."
                        },
                    )
                }
                working = prepareForTagging(scratch, content, context.cacheDir)

                // Saving an MP4 tag rewrites the container, and that rewrite keeps only the
                // audio: measured on a two-track file, the video samples were dropped and
                // the file lost more than half its size while the audio came out intact.
                // A tag edit must not quietly delete part of the file, so a file with a
                // video track is refused instead.
                if (content.format == AudioFormat.M4A && hasVideoTrack(working)) {
                    return@withContext MetadataWriteResult.Failed(
                        "This file carries a video track — often an embedded cover — and " +
                            "saving tags would drop it, so Soundvibe left the file alone.",
                    )
                }

                // Asked here, and not before the copy: reading the file needs no consent,
                // so everything that can refuse the edit has already run, and the system
                // only ever raises its dialog for a file this is actually going to write.
                // From Android 11 the app cannot modify media it did not create, and a yes
                // grants write access to that item for the rest of the process.
                if (askForConsent && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val request = MediaStore.createWriteRequest(context.contentResolver, listOf(uri))
                    // The launcher hands the intent to the Activity, which is a main-thread
                    // call; this whole block runs on the IO dispatcher.
                    val answer = withContext(Dispatchers.Main) { consent.request(request.intentSender) }
                    when (answer) {
                        ConsentResult.GRANTED -> Unit
                        ConsentResult.DENIED -> return@withContext MetadataWriteResult.Declined
                        ConsentResult.UNAVAILABLE -> return@withContext MetadataWriteResult.Failed(
                            "Soundvibe needs to be on screen to ask for permission.",
                        )
                    }
                }

                val audioFile = readForTagging(working, content.format)
                // getTagOrCreateAndSetDefault, not getTag: a file with no tag block at all
                // returns null and every setField below would then fail on it.
                val tag = audioFile.tagOrCreateAndSetDefault
                title?.let { tag.setField(FieldKey.TITLE, it) }
                artist?.let { tag.setField(FieldKey.ARTIST, it) }
                album?.let { tag.setField(FieldKey.ALBUM, it) }
                if (cover != null) {
                    // Replaced, not added: a file that already carries three pictures and
                    // gains a fourth shows whichever one the reader picks first, which from
                    // the user's side is the cover not having changed. Deleting when there is
                    // nothing to delete is not a failure worth propagating.
                    runCatching { tag.deleteArtworkField() }
                    tag.setField(
                        ArtworkFactory.getNew().apply {
                            binaryData = cover
                            mimeType = "image/jpeg"
                            description = ""
                            pictureType = PictureTypes.DEFAULT_ID
                            // FLAC and Ogg store the picture's dimensions beside it, and they
                            // come from decoding the bytes rather than from the file being
                            // written. Without this those two get a cover declared 0x0.
                            setImageFromData()
                        },
                    )
                }
                AudioFileIO.write(audioFile)

                // "rwt" truncates first. Without it a re-tagged file that came out shorter
                // than the original would leave the tail of the old one behind, which for
                // audio means a burst of noise at the end of the track.
                context.contentResolver.openOutputStream(uri, "rwt")?.use { output ->
                    working.inputStream().use { it.copyTo(output) }
                } ?: return@withContext MetadataWriteResult.Failed(
                    "Could not write back to the file.",
                )

                // MediaProvider re-indexes a file it owns when a writable descriptor is
                // closed, so the media database catches up on its own from here.
                MetadataWriteResult.Success(
                    song.copy(
                        title = title ?: song.title,
                        artist = artist ?: song.artist,
                        album = album ?: song.album,
                        // The bytes changed, and the cover cache is keyed on this — see
                        // SongArtwork. MediaStore settles on its own DATE_MODIFIED when it
                        // reindexes; until then this is the same answer to within a second,
                        // and it is available now.
                        modifiedAtMs = System.currentTimeMillis(),
                    ),
                )
            } catch (e: Exception) {
                // JAudiotagger throws a family of checked exceptions for unreadable headers,
                // unsupported variants and IO. They all mean the same thing to the caller, so
                // only the message is worth surfacing — but this fork ships no message bundle,
                // so plenty of them arrive with `message` null.
                //
                // The stack goes to the log because the catch is the end of the line: without
                // it a failed save leaves nothing behind anywhere, and a release build cannot
                // be diagnosed at all. Line numbers survive R8 (see proguard-rules.pro), so
                // `retrace` turns this back into real names.
                logDebug(LOG, "could not write tags to ${song.format.label}: ${e.stackTraceToString()}")

                // For the MP4 family the exception on its own says almost nothing — every
                // shape of trouble arrives as "does not appear to be an Mp4 file" — so the
                // real box layout goes to the log next to it. Read independently of the
                // library, so a parser bug in it cannot hide the answer.
                if (song.format == AudioFormat.M4A) {
                    logDebug(LOG, "mp4 layout of ${song.uri}: ${describeMp4Boxes(working)}")
                }

                // Never the class name: in a release build that is whatever R8 renamed it to,
                // and "uw3" on screen is worse than saying nothing useful at all.
                MetadataWriteResult.Failed(
                    e.message?.takeIf { it.isNotBlank() }
                        ?: "Couldn't save the tags on this file.",
                )
            } finally {
                scratch.delete()
                working.delete()
            }
        }
    }
}

/**
 * What a file actually holds, as opposed to what it is called.
 *
 * @param format the container found in the bytes.
 * @param contentOffset where that container starts — non-zero when an ID3 block sits in
 *   front of it.
 */
private class AudioContent(val format: AudioFormat, val contentOffset: Long)

/**
 * Reads the first bytes of the file to find out what it really is.
 *
 * The extension and the MIME type are both guesses. MediaStore derives the MIME type from
 * the name in most cases, so a `.m4a` that is really an MP3 is indexed as `audio/mp4` and
 * every guess downstream agrees with the mistake. JAudiotagger then picks its reader from
 * the extension, and an MP3 handed to the MP4 reader fails as "This file does not appear to
 * be an Mp4 file" — a message about the container that never mentions the real problem.
 *
 * An ID3v2 block in front of the audio is normal in an MP3 and is what the MP3 reader looks
 * for first, so its length is measured here rather than assumed: four *syncsafe* bytes, the
 * high bit of each unused, hence the 7-bit shifts. [contentOffset][AudioContent.contentOffset]
 * is where the audio starts after it.
 *
 * Answers [AudioFormat.OTHER] when the bytes match nothing it knows, which the caller turns
 * into the refusal — by then on the evidence of the file itself rather than of its name.
 */
private fun sniffAudio(file: File): AudioContent = RandomAccessFile(file, "r").use { raf ->
    val head = ByteArray(12)
    if (raf.length() < head.size) return AudioContent(AudioFormat.OTHER, 0L)
    raf.readFully(head)

    var offset = 0L
    if (head.startsWith("ID3")) {
        val flags = head[5].toInt()
        val body = (head[6].toInt() and 0x7F shl 21) or
            (head[7].toInt() and 0x7F shl 14) or
            (head[8].toInt() and 0x7F shl 7) or
            (head[9].toInt() and 0x7F)
        // Bit 4 of the flags adds a copy of the header at the end of the tag.
        offset = 10L + body + if (flags and 0x10 != 0) 10 else 0
        if (offset + head.size > raf.length()) return AudioContent(AudioFormat.OTHER, 0L)
        raf.seek(offset)
        raf.readFully(head)
    }

    val format = when {
        // "ftyp" is at bytes 4..8 of an MP4: the first four are the box's size.
        head.copyOfRange(4, 8).decodeToString() == "ftyp" -> AudioFormat.M4A
        head.startsWith("fLaC") -> AudioFormat.FLAC
        head.startsWith("OggS") -> oggCodec(file, offset)
        head.startsWith("RIFF") && head.copyOfRange(8, 12).decodeToString() == "WAVE" -> AudioFormat.WAV
        // An MPEG frame starts with eleven set bits. The two after them are the layer, and
        // 00 there is not MPEG at all but raw AAC in an ADTS frame, which has no tag block.
        head[0].toInt() and 0xFF == 0xFF && head[1].toInt() and 0xE0 == 0xE0 ->
            if (head[1].toInt() and 0x06 == 0) AudioFormat.AAC else AudioFormat.MP3
        // An ID3 block and nothing recognisable behind it: the block is the tag, and MP3 is
        // the only thing that carries one this way often enough to be worth assuming.
        offset > 0L -> AudioFormat.MP3
        else -> AudioFormat.OTHER
    }
    AudioContent(format, offset)
}

/**
 * Which codec an Ogg stream carries, since the container holds several and each has its own
 * reader and writer.
 *
 * The codec announces itself at the start of the first page's payload — `OpusHead` for Opus,
 * `vorbis` for Vorbis — and the payload begins after the 27-byte page header and the
 * segment table, whose length the 27th byte gives. Anything else in there (FLAC or Speex in
 * Ogg, say) has no tag writer, so it is left as [AudioFormat.OTHER] and refused.
 */
private fun oggCodec(file: File, pageStart: Long): AudioFormat = try {
    RandomAccessFile(file, "r").use { raf ->
        raf.seek(pageStart + 26)
        val segments = raf.read()
        raf.seek(pageStart + 27 + segments)
        val codec = ByteArray(8).also(raf::readFully).decodeToString()
        when {
            codec == "OpusHead" -> AudioFormat.OPUS
            codec.startsWith("vorbis") -> AudioFormat.OGG
            else -> AudioFormat.OTHER
        }
    }
} catch (e: Exception) {
    AudioFormat.OTHER
}

private fun ByteArray.startsWith(ascii: String): Boolean =
    size >= ascii.length && copyOfRange(0, ascii.length).decodeToString() == ascii

/**
 * Puts the copy under the extension its content calls for, since that is what selects the
 * reader and the writer, and takes off anything sitting in front of that content.
 *
 * The second part only ever applies to MP4. An ID3 block before the audio is where an MP3
 * keeps its tags, so there it stays; an MP4 has no legal place for one, its readers all
 * start at byte zero, and every one of them is defeated by the block. Dropping it loses
 * nothing that is not about to be rewritten into the file's own tag box anyway.
 *
 * Returns the file to work on, which is the same one renamed unless the content had to be
 * moved. The caller deletes whichever files are left behind.
 */
private fun prepareForTagging(scratch: File, content: AudioContent, cacheDir: File): File {
    val target = File.createTempFile("tagcontent", ".${content.format.tagExtension}", cacheDir)

    if (content.contentOffset > 0L && content.format == AudioFormat.M4A) {
        RandomAccessFile(scratch, "r").use { raf ->
            raf.seek(content.contentOffset)
            target.outputStream().use { out ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val read = raf.read(buffer)
                    if (read <= 0) break
                    out.write(buffer, 0, read)
                }
            }
        }
        return target
    }

    // renameTo needs the destination free, and both files are in the same directory, so
    // this is a rename rather than a copy of the whole track.
    target.delete()
    return if (scratch.renameTo(target)) target else scratch
}

/**
 * Whether the MP4 holds a track of video, which for a file offered as music is usually the
 * cover art carried as a one-frame picture rather than an actual video.
 *
 * Read here rather than through the library because the answer decides whether a file is
 * written at all: JAudiotagger's own check is the one that refuses the file outright, and
 * its writer, once past that check, silently drops the track. Neither is a basis for a
 * decision about the user's file.
 *
 * A `vide` handler in `moov/trak/mdia/hdlr` is the marker. Anything unreadable answers
 * false: the write that follows either works or fails on its own terms, which is a better
 * outcome than refusing a file over a box this walk could not follow.
 */
private fun hasVideoTrack(file: File): Boolean = try {
    RandomAccessFile(file, "r").use { raf ->
        var video = false
        raf.forEachBox(0L, raf.length()) { moov, moovStart, moovEnd ->
            if (moov == "moov") raf.forEachBox(moovStart, moovEnd) { trak, trakStart, trakEnd ->
                if (trak == "trak") raf.forEachBox(trakStart, trakEnd) { mdia, mdiaStart, mdiaEnd ->
                    if (mdia == "mdia") raf.forEachBox(mdiaStart, mdiaEnd) { hdlr, hdlrStart, _ ->
                        // In a hdlr box the handler type follows four bytes of version and
                        // flags and four reserved ones.
                        if (hdlr == "hdlr") {
                            raf.seek(hdlrStart + 8)
                            val type = ByteArray(4).also(raf::readFully).decodeToString()
                            if (type == "vide") video = true
                        }
                    }
                }
            }
        }
        video
    }
} catch (e: Exception) {
    false
}

/**
 * Walks the boxes between [start] and [end], handing each one its type and the bounds of its
 * payload. Every step seeks for itself, so the calls can be nested to descend a level.
 */
private inline fun RandomAccessFile.forEachBox(
    start: Long,
    end: Long,
    action: (type: String, payloadStart: Long, payloadEnd: Long) -> Unit,
) {
    var offset = start
    while (offset + 8 <= end) {
        seek(offset)
        val declared = readInt().toLong() and 0xFFFFFFFFL
        val type = ByteArray(4).also(::readFully).decodeToString()
        // Size 1 puts the real one in a 64-bit field after the type; size 0 means the box
        // runs to the end of what contains it.
        val header = if (declared == 1L) 16L else 8L
        val size = when (declared) {
            1L -> readLong()
            0L -> end - offset
            else -> declared
        }
        if (size < header || offset + size > end) return
        action(type, offset + header, offset + size)
        offset += size
    }
}

/**
 * The first bytes of the file, in hex and as text, from the start and again from
 * [contentOffset] when something was skipped to get there.
 *
 * Purely for the log, and the only evidence left when a file is refused for not looking like
 * anything the sniff knows.
 */
private fun describeHead(file: File, contentOffset: Long): String = try {
    RandomAccessFile(file, "r").use { raf ->
        buildString {
            append("size=").append(raf.length())
            append(" head=").append(raf.hexAt(0L))
            if (contentOffset > 0L) {
                append(" at+").append(contentOffset).append('=').append(raf.hexAt(contentOffset))
            }
        }
    }
} catch (e: Exception) {
    "unreadable"
}

private fun RandomAccessFile.hexAt(offset: Long): String {
    if (offset >= length()) return "past end of file"
    seek(offset)
    val bytes = ByteArray(minOf(16L, length() - offset).toInt())
    readFully(bytes)
    val hex = bytes.joinToString(" ") { (it.toInt() and 0xFF).toString(16).padStart(2, '0') }
    val text = bytes.map { b ->
        val c = b.toInt().toChar()
        if (c.code in 32..126) c else '.'
    }.joinToString("")
    return "[$hex] \"$text\""
}

/**
 * The top-level box layout of an MP4, as its own bytes describe it.
 *
 * JAudiotagger reports every structural problem with one message — "This file does not
 * appear to be an Mp4 file" — which it raises whenever its scan of the top-level boxes ends
 * without having found `moov`. That happens for a genuinely broken file, but also for a
 * perfectly playable one whose boxes it cannot walk: a box declaring size 0 ("runs to the
 * end of the file", legal for the last one) desynchronises its reader, and from there it
 * never reaches a `moov` that sits further on.
 *
 * Telling those apart needs the layout, and reading it with the same library that just
 * failed would only repeat its mistake — so this walks the boxes directly. Diagnostic only:
 * nothing decides anything on the result, it is logged next to the stack trace.
 */
private fun describeMp4Boxes(file: File): String = try {
    buildString {
        append("size=").append(file.length())
        RandomAccessFile(file, "r").use { raf ->
            var offset = 0L
            var boxes = 0
            while (offset + 8 <= raf.length() && boxes < 32) {
                raf.seek(offset)
                // A box header is a 32-bit big-endian size followed by four ASCII bytes of
                // type. Size counts the header itself; 1 means the real size is a 64-bit
                // field after the type, and 0 means the box runs to the end of the file.
                val declared = raf.readInt().toLong() and 0xFFFFFFFFL
                val type = ByteArray(4).also(raf::readFully)
                    .joinToString("") { b ->
                        val c = b.toInt().toChar()
                        if (c.isLetterOrDigit() || c == ' ') c.toString() else "?"
                    }
                val size = when (declared) {
                    1L -> raf.readLong()
                    0L -> raf.length() - offset
                    else -> declared
                }
                append(' ').append(type).append('@').append(offset).append('(').append(size)
                if (declared == 0L) append(",declared 0")
                if (declared == 1L) append(",64bit")
                if (offset + size > raf.length()) append(",OVERRUNS EOF")
                append(')')
                if (size < 8) {
                    append(" <- stops here")
                    break
                }
                offset += size
                boxes++
            }
        }
    }
} catch (e: Exception) {
    "unreadable: ${e.stackTraceToString().lineSequence().first()}"
}

/**
 * Opens the copy for tagging, taking JAudiotagger's MP4 reader apart on the way.
 *
 * `AudioFileIO.read` runs two passes: the audio header and then the tag. For an MP4 the
 * header pass (Mp4InfoReader) walks every `trak` in the file and throws
 * `CannotReadVideoException` — "This file appears to be an Mp4 Video file, video files are
 * not supported" — the moment one of them has a `vide` handler.
 *
 * That rejects a lot of perfectly ordinary music. An `.m4a` written by ffmpeg or yt-dlp
 * carries its cover art as an attached picture, and an attached picture *is* a video track
 * as far as that check is concerned. The audio is fine and the `ilst` box is fine; the file
 * is refused over its artwork.
 *
 * Nothing in a tag edit needs the audio header — sample rate and bitrate are read from the
 * file, never written back — so the MP4 path skips it: [Mp4TagReader] alone, wrapped in the
 * same [AudioFile] the writer expects. `Mp4TagWriter` has no such check, so the save that
 * follows still goes through the normal `AudioFileIO.write`. Every other format keeps the
 * two-pass read, where the header pass is not in the way.
 */
private fun readForTagging(file: File, format: AudioFormat): AudioFile =
    if (format == AudioFormat.M4A) {
        RandomAccessFile(file, "r").use { raf ->
            AudioFile(file, Mp4AudioHeader(), Mp4TagReader().read(raf)).apply {
                // Normally set by the reader that was skipped here, and not decoration:
                // `AudioFileIO.write` picks the writer from this field and not from the
                // file's name, so without it the save ends in "No Writer associated with
                // this extension:null".
                ext = AudioFormat.M4A.tagExtension
            }
        }
    } else {
        AudioFileIO.read(file)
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
        // Both are Ogg streams and the suffix is what tells the two codecs apart, which is
        // why the sniff reads the codec header rather than trusting either name.
        AudioFormat.OGG -> "ogg"
        AudioFormat.OPUS -> "opus"
        AudioFormat.AAC, AudioFormat.OTHER -> null
    }
