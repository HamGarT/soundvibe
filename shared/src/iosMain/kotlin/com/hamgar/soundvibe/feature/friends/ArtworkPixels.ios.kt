package com.hamgar.soundvibe.feature.friends

import androidx.compose.ui.graphics.asComposeImageBitmap
import coil3.Image
import coil3.toBitmap

internal actual fun readArtworkPixels(image: Image): ArtworkPixels? {
    val bitmap = image.toBitmap(width = 96, height = 96).asComposeImageBitmap()
    val pixels = IntArray(bitmap.width * bitmap.height)
    bitmap.readPixels(pixels)
    return ArtworkPixels(pixels, bitmap.width, bitmap.height)
}
