package com.hamgar.soundvibe.feature.friends

import coil3.Image

internal data class ArtworkPixels(val pixels: IntArray, val width: Int, val height: Int)

/** Reads a small software bitmap from Coil's decoded image for color selection. */
internal expect fun readArtworkPixels(image: Image): ArtworkPixels?
