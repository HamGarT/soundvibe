package com.hamgar.soundvibe.core.designsystem.component

/**
 * Whether this device can blur a captured layer at all.
 *
 * The one platform difference frosted glass has, and it is Android's: `GraphicsLayer`'s
 * `renderEffect` is documented as *"only supported on Android 12 and above. Attempts to use
 * this Modifier on older Android versions will be ignored"* — ignored silently, which is the
 * awkward part. Without this check an Android 10 device would record two full-screen layers
 * and draw an unblurred copy of the screen behind the dim, paying for a capture that produces
 * pixels identical to the ones already there.
 *
 * Not a `minSdk` matter: the floor is 29, for the Opus encoder, and moving it to 31 to buy a
 * decoration would drop devices to gain a nicer dim.
 *
 * iOS answers true at every version it runs on — Compose draws through Skia there, and the
 * blur is `ImageFilter.makeBlur`, which has no version behind it to be missing.
 */
expect val isBackdropBlurSupported: Boolean
