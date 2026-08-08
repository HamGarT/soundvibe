package com.hamgar.soundvibe.core.permissions

actual class PermissionController {
    actual fun hasAudioLibraryAccess(): Boolean = true
    actual suspend fun requestAudioLibraryAccess(): PermissionStatus = PermissionStatus.Granted
}
