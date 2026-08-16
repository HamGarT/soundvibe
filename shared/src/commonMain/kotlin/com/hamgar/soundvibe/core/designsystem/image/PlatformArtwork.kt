package com.hamgar.soundvibe.core.designsystem.image

import coil3.ImageLoader

/**
 * Teaches the image loader to resolve [com.hamgar.soundvibe.domain.model.SongArtwork].
 *
 * Android reads the cover embedded in the audio file and falls back to the album-art table.
 * iOS has no equivalent lookup yet, so the artwork simply fails to load and callers show their
 * placeholder — the same thing they showed before, since the iOS scanner never filled in an
 * album art URI either.
 */
expect fun ImageLoader.Builder.withPlatformArtwork(): ImageLoader.Builder
