package com.hamgar.soundvibe.feature.friends

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.request.allowHardware
import com.hamgar.soundvibe.domain.model.SongArtwork

@Composable
internal actual fun paletteArtworkModel(artwork: SongArtwork): Any {
    val context = LocalPlatformContext.current
    return remember(artwork, context) {
        ImageRequest.Builder(context).data(artwork).allowHardware(false).build()
    }
}
