package com.hamgar.soundvibe.core.artwork

/**
 * Not yet implemented, for the same reason as
 * [com.hamgar.soundvibe.core.background.BackgroundImagePicker] on this platform: the real
 * version is a `PHPickerViewController` bridged through `suspendCancellableCoroutine`, which
 * cannot be compiled or run anywhere but on macOS with Xcode.
 *
 * Returning null degrades cleanly — the caller reads it as a cancelled pick — and there is
 * nothing to write it into either way, since `MediaMetadataWriter.ios` reports
 * [com.hamgar.soundvibe.domain.model.MetadataWriteResult.Unsupported].
 */
actual class CoverImagePicker {
    actual suspend fun pickAsJpeg(): ByteArray? = null
}
