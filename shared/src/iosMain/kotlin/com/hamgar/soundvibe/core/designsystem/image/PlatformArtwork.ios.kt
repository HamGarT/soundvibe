package com.hamgar.soundvibe.core.designsystem.image

import coil3.ImageLoader

/**
 * No artwork resolution on iOS yet.
 *
 * The iOS scanner does not fill in an album art URI, so songs there have never shown a cover
 * and still do not: the load fails and every caller falls back to its placeholder, exactly as
 * before. Reading the embedded picture through AVFoundation would be the way in when it is
 * wanted.
 */
actual fun ImageLoader.Builder.withPlatformArtwork(): ImageLoader.Builder = this
