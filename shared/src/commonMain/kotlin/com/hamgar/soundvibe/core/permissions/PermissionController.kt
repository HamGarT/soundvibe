package com.hamgar.soundvibe.core.permissions

enum class PermissionStatus { Granted, Denied }

/**
 * Gates access to the device's audio library. On Android this is a real runtime
 * permission (READ_MEDIA_AUDIO / READ_EXTERNAL_STORAGE). On iOS there is nothing to
 * grant — the scanner only ever reads the app's own sandboxed storage — so the actual
 * always reports Granted.
 */
expect class PermissionController {
    fun hasAudioLibraryAccess(): Boolean
    suspend fun requestAudioLibraryAccess(): PermissionStatus
}
