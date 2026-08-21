package com.hamgar.soundvibe.core.designsystem.component

import android.os.Build

/** Android 12 is where `RenderNode.setRenderEffect` arrived; below it the call does nothing. */
actual val isBackdropBlurSupported: Boolean
    get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
