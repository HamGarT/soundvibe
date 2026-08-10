package com.hamgar.soundvibe.data.mediasource

import android.content.ContentUris
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.hamgar.soundvibe.domain.model.AudioFormat
import com.hamgar.soundvibe.domain.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

actual class MediaFileScanner(private val context: Context) {

    actual suspend fun scan(): List<Song> = withContext(Dispatchers.IO) {
        val songs = mutableListOf<Song>()
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        // BITRATE only exists from API 29. Asking for it below that throws on query rather
        // than returning a null column, so it is added to the projection conditionally and
        // read back by name — hence `getColumnIndex`, not `getColumnIndexOrThrow`, for it.
        val projection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.ALBUM_ID)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.TRACK)
            add(MediaStore.Audio.Media.SIZE)
            add(MediaStore.Audio.Media.DISPLAY_NAME)
            add(MediaStore.Audio.Media.DATE_ADDED)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Audio.Media.BITRATE)
            }
        }.toTypedArray()
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"

        context.contentResolver.query(collection, projection, selection, null, null)?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val trackCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TRACK)
            val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
            val displayNameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
            val dateAddedCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
            // -1 below API 29, where it was never asked for.
            val bitrateCol = cursor.getColumnIndex(MediaStore.Audio.Media.BITRATE)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val contentUri = ContentUris.withAppendedId(collection, id)
                val albumId = cursor.getLong(albumIdCol)
                val artUri = ContentUris.withAppendedId(
                    Uri.parse("content://media/external/audio/albumart"),
                    albumId,
                )

                val displayName = cursor.getString(displayNameCol).orEmpty()
                val sizeBytes = cursor.getLong(sizeCol)
                val durationMs = cursor.getLong(durationCol)

                songs += Song(
                    id = id.toString(),
                    uri = contentUri.toString(),
                    title = cursor.getString(titleCol) ?: "Unknown",
                    artist = cursor.getString(artistCol) ?: "Unknown artist",
                    album = cursor.getString(albumCol) ?: "Unknown album",
                    durationMs = durationMs,
                    format = AudioFormat.fromExtension(displayName.substringAfterLast('.', "")),
                    sizeBytes = sizeBytes,
                    // MediaStore reports bits per second; the UI reads kbps. It is also
                    // routinely 0 or absent for a file the media scanner only half-indexed,
                    // which is as unusable as no column at all — both fall through to the
                    // figure derived from the file itself.
                    bitrateKbps = cursor.getIntOrNull(bitrateCol)?.div(1000)?.takeIf { it > 0 }
                        ?: averageBitrateKbps(sizeBytes, durationMs),
                    trackNumber = cursor.getIntOrNull(trackCol),
                    albumArtUri = artUri.toString(),
                    // MediaStore stores DATE_ADDED in *seconds*, unlike almost every other
                    // Android timestamp. Without this conversion every song looks like it
                    // arrived in 1970.
                    dateAddedEpochMs = cursor.getLong(dateAddedCol) * 1000L,
                )
            }
        }
        songs
    }
}

/** Also tolerates the -1 [Cursor.getColumnIndex] returns for a column that was never
 *  projected — reading at that index would throw rather than give back null. */
private fun Cursor.getIntOrNull(columnIndex: Int): Int? =
    if (columnIndex < 0 || isNull(columnIndex)) null else getInt(columnIndex)
