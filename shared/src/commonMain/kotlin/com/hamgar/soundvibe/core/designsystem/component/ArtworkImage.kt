package com.hamgar.soundvibe.core.designsystem.component

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage

/**
 * Cover art, with [StripedArtwork] standing in whenever there is none to show.
 *
 * The stripes cover all three of "no URI", "still loading" and "failed to load" — on a list
 * that scrolls, a spinner per row would be noisier than the placeholder the row would settle
 * on anyway, and a failed load looks the same as a track that never had art.
 *
 * @param model the artwork locator, normally [com.hamgar.soundvibe.domain.model.Song.albumArtUri].
 *   Null renders the placeholder without going near the image loader.
 */
@Composable
fun ArtworkImage(
    model: Any?,
    modifier: Modifier = Modifier,
    size: Dp = 46.dp,
    cornerRadius: Dp = 9.dp,
    contentDescription: String? = null,
) {
    if (model == null) {
        StripedArtwork(modifier = modifier, size = size, cornerRadius = cornerRadius)
        return
    }

    val fallback: @Composable () -> Unit = {
        StripedArtwork(size = size, cornerRadius = cornerRadius)
    }

    SubcomposeAsyncImage(
        model = model,
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius)),
        loading = { fallback() },
        error = { fallback() },
    )
}
