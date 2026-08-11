package com.hamgar.soundvibe.core.background

/**
 * Longest edge, in pixels, a stored background is scaled down to.
 *
 * The image is drawn full-bleed behind every screen, so it only ever needs to cover the
 * display. A modern phone camera hands back something around 4000px wide; decoding that at
 * full size to paint it behind a scrolling list is tens of megabytes of bitmap for pixels
 * nobody can see. 2560 covers the tallest phone screens with room for the crop.
 */
internal const val MaxBackgroundEdgePx = 2560

/**
 * Picks an image from the device and takes a copy of it the app owns.
 *
 * Copying rather than storing the picker's URI is the whole reason this exists on the data
 * side: the read grant behind a `content://` does not survive the process, and on Android it
 * can be revoked the moment the user edits or deletes the photo. A background that silently
 * vanished on the next cold start would be indistinguishable from a bug.
 *
 * The Android implementation needs an Activity for the system picker and picks one up through
 * `attach`, the same way [com.hamgar.soundvibe.core.permissions.PermissionController] does —
 * see that class for why the Activity is not held in the constructor.
 */
expect class BackgroundImagePicker {

    /**
     * Opens the system photo picker and returns the absolute path of the stored copy, or null
     * if the user cancelled, no picker could be opened, or the image could not be read.
     */
    suspend fun pickAndStore(): String?

    /** Deletes a stored copy. Silent if the file is already gone. */
    fun discard(path: String)
}
