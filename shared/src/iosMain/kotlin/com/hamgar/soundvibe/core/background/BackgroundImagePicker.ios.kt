package com.hamgar.soundvibe.core.background

/**
 * Not yet implemented.
 *
 * **This is a deliberate stub, not an oversight.** The real version is a `PHPickerViewController`
 * presented from the key window's root controller, with its delegate bridged through
 * `suspendCancellableCoroutine`, then `UIImage` → downscale → JPEG into the app's Documents
 * directory. That is a hundred lines of UIKit interop that cannot be compiled — let alone
 * run — anywhere but on macOS with Xcode, and this was written on Windows.
 *
 * Shipping unverified interop would be worse than shipping nothing: it would fail at the
 * user's first tap rather than at the developer's first build. Returning null degrades
 * cleanly instead — `pickAndStore` reports a cancelled pick, and the settings screen shows
 * the background as unset, which is exactly what it is on this platform.
 *
 * [discard] is a no-op for the matching reason: nothing here ever wrote a file.
 */
actual class BackgroundImagePicker {
    actual suspend fun pickAndStore(): String? = null
    actual fun discard(path: String) = Unit
}
