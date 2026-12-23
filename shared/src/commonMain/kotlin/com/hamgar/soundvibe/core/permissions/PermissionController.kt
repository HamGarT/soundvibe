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

    /**
     * Whether the OS will no longer show the request dialog, so re-asking returns a denial
     * without ever drawing anything. Android does this once the user has refused twice (or
     * ticked "don't ask again"); it is the point past which only the system app settings can
     * turn access back on, and a caller that keeps offering "try again" is lying to the user.
     */
    fun isAudioLibraryAccessPermanentlyDenied(): Boolean

    /** Opens the platform screen where the user can re-grant access by hand. */
    fun openAppSettings()
}
