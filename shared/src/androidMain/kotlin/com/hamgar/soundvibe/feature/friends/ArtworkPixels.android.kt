package com.hamgar.soundvibe.feature.friends

import coil3.Image
import coil3.toBitmap

internal actual fun readArtworkPixels(image: Image): ArtworkPixels? {
    val bitmap = image.toBitmap(width = 96, height = 96)
    val pixels = IntArray(bitmap.width * bitmap.height)
    bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
    return ArtworkPixels(pixels, bitmap.width, bitmap.height)
}
