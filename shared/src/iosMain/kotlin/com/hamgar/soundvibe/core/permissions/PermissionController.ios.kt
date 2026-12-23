package com.hamgar.soundvibe.core.permissions

actual class PermissionController {
    actual fun hasAudioLibraryAccess(): Boolean = true
    actual suspend fun requestAudioLibraryAccess(): PermissionStatus = PermissionStatus.Granted

    // Apple Music library access is not consulted anywhere yet, so there is no denial to be
    // permanent and no settings screen to send anyone to.
    actual fun isAudioLibraryAccessPermanentlyDenied(): Boolean = false
    actual fun openAppSettings() = Unit
}
