package com.hamgar.soundvibe.data.mediasource

import com.hamgar.soundvibe.domain.model.AudioFormat
import com.hamgar.soundvibe.domain.model.Song
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import platform.AVFoundation.AVMetadataCommonKeyAlbumName
import platform.AVFoundation.AVMetadataCommonKeyArtist
import platform.AVFoundation.AVMetadataCommonKeyTitle
import platform.AVFoundation.AVMetadataItem
import platform.AVFoundation.AVMetadataKeySpaceCommon
import platform.AVFoundation.AVURLAsset
import platform.AVFoundation.commonMetadata
import platform.AVFoundation.duration
import platform.AVFoundation.metadataItemsFromArray
import platform.CoreMedia.CMTimeGetSeconds
import platform.Foundation.NSDate
import platform.Foundation.NSDirectoryEnumerationSkipsHiddenFiles
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileCreationDate
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileSize
import platform.Foundation.NSNumber
import platform.Foundation.NSURL
import platform.Foundation.NSUserDomainMask
import platform.Foundation.timeIntervalSince1970

private val SUPPORTED_EXTENSIONS = setOf("mp3", "m4a", "wav", "flac", "aac", "aiff")

/**
 * iOS apps are sandboxed and have no equivalent of Android's MediaStore: there is no
 * system-wide "device music library" a third-party app can just query. This scans the
 * app's own Documents directory instead, which iOS exposes in the Files app when
 * UIFileSharingEnabled / LSSupportsOpeningDocumentsInPlace are set (see Info.plist) —
 * users add files to the library the same way they would to any other Files-app-visible
 * app. Swapping this for MPMediaQuery against the user's iTunes/Music library is a valid
 * alternative but requires the NSAppleMusicUsageDescription entitlement and a different
 * permission flow; left as a follow-up.
 */
@OptIn(ExperimentalForeignApi::class)
actual class MediaFileScanner {

    actual suspend fun scan(): List<Song> = withContext(Dispatchers.Default) {
        val fileManager = NSFileManager.defaultManager
        val documents = fileManager.URLsForDirectory(NSDocumentDirectory, NSUserDomainMask)
            .firstOrNull() as? NSURL
            ?: return@withContext emptyList()

        val enumerator = fileManager.enumeratorAtURL(
            documents,
            null,
            NSDirectoryEnumerationSkipsHiddenFiles,
            null,
        )

        val files = mutableListOf<NSURL>()
        while (true) {
            val next = enumerator?.nextObject() as? NSURL ?: break
            if (next.pathExtension?.lowercase() in SUPPORTED_EXTENSIONS) {
                files += next
            }
        }

        files.mapIndexed { index, url -> url.toSong(index) }
    }

    private fun NSURL.toSong(index: Int): Song {
        val asset = AVURLAsset(this, null)
        val durationSeconds = CMTimeGetSeconds(asset.duration)
        val metadata = asset.commonMetadata

        fun value(key: String?): String? {
            val items = AVMetadataItem.metadataItemsFromArray(metadata, key, AVMetadataKeySpaceCommon)
            val item = items.firstOrNull() as? AVMetadataItem
            return item?.value?.toString()
        }

        val fileName = lastPathComponent ?: "Unknown"
        val filePath = path ?: fileName

        // One stat call for both attributes rather than one each.
        val attributes = path?.let { NSFileManager.defaultManager.attributesOfItemAtPath(it, null) }
        val sizeBytes = (attributes?.get(NSFileSize) as? NSNumber)?.longLongValue ?: 0L
        val createdAt = (attributes?.get(NSFileCreationDate) as? NSDate)?.timeIntervalSince1970 ?: 0.0
        val durationMs = if (durationSeconds.isFinite()) (durationSeconds * 1000).toLong() else 0L


        return Song(
            id = filePath,
            uri = filePath,
            title = value(AVMetadataCommonKeyTitle) ?: fileName.substringBeforeLast('.'),
            artist = value(AVMetadataCommonKeyArtist) ?: "Unknown artist",
            album = value(AVMetadataCommonKeyAlbumName) ?: "Unknown album",
            durationMs = durationMs,
            format = AudioFormat.fromExtension(pathExtension.orEmpty()),
            sizeBytes = sizeBytes,
            // Derived from the file rather than read off the asset. AVFoundation can be more
            // precise — `asset.tracks.first().estimatedDataRate` is the audio track's own
            // rate, excluding the cover art and tags the file size counts — and swapping it
            // in here is a two-line change worth making next time this is built on a Mac.
            bitrateKbps = averageBitrateKbps(sizeBytes, durationMs),
            trackNumber = index,
            // Files arrive here by being copied in (Files app, iTunes sync), so the creation
            // date is when this device got the track — the same thing DATE_ADDED means on
            // Android, rather than the recording's own date.
            dateAddedEpochMs = (createdAt * 1000).toLong(),
        )
    }
}
