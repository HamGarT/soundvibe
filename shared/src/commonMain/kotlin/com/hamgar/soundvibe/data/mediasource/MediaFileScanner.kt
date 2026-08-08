package com.hamgar.soundvibe.data.mediasource

import com.hamgar.soundvibe.domain.model.Song

/**
 * Enumerates audio files already stored on the device. Never touches the network.
 * Android reads the MediaStore index; iOS reads the app's on-device document storage
 * (see the actual for how users get files onto the device).
 */
expect class MediaFileScanner {
    suspend fun scan(): List<Song>
}
