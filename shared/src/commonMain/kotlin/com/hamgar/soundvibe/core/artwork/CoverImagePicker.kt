package com.hamgar.soundvibe.core.artwork

/**
 * Longest edge, in pixels, a picked cover is scaled down to before it goes into the file.
 *
 * A cover is drawn at the size of a phone screen at most, and every byte of it is copied into
 * the audio file itself — into *each* audio file, when a whole album is retagged. A camera
 * photo at full size would add several megabytes to every track for pixels no screen will
 * ever show. 1000 is what the streaming services settled on for the same reason.
 */
internal const val MaxCoverEdgePx = 1000

/**
 * Picks an image from the device and hands back the bytes to embed as cover art.
 *
 * Bytes rather than a path, unlike [com.hamgar.soundvibe.core.background.BackgroundImagePicker]:
 * a background is stored and referenced for as long as it is set, while a cover is written
 * into the audio file and the picked image has no life of its own afterwards. Keeping a copy
 * on disk would be a file nobody ever deletes.
 *
 * The Android implementation needs an Activity for the system picker and takes one through
 * `attach`, the same slot arrangement the rest of the pickers use.
 */
expect class CoverImagePicker {

    /**
     * Opens the system photo picker and returns the chosen image as JPEG, scaled down to
     * [MaxCoverEdgePx], or null if the user cancelled or the image could not be read.
     */
    suspend fun pickAsJpeg(): ByteArray?
}
