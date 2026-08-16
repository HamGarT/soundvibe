package com.hamgar.soundvibe.core.designsystem.component

import androidx.compose.foundation.layout.Box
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
 * @param model the artwork locator, normally a [com.hamgar.soundvibe.domain.model.SongArtwork]
 *   from [com.hamgar.soundvibe.domain.model.artwork]. Null renders the placeholder without
 *   going near the image loader.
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

/**
 * Cover art filling whatever box it is given, with a caller-supplied stand-in.
 *
 * Separate from [ArtworkImage] on both counts. That one is the *thumbnail*: it owns a square
 * size and a corner radius, which is right for a list row and wrong for a panel that has to
 * fill an arbitrary slice of a strip. And its placeholder is fixed, whereas the caller here
 * needs the art to fall back to the surrounding pattern rather than to the generic thumbnail
 * stripes — a placeholder that does not match its neighbours reads as a broken image.
 *
 * [placeholder] covers all three of "no URI", "still loading" and "failed to load", for the
 * same reason [ArtworkImage] does: a spinner would be louder than the state it settles into.
 */
@Composable
fun ArtworkFill(
    model: Any?,
    placeholder: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
) {
    if (model == null) {
        Box(modifier = modifier) { placeholder() }
        return
    }

    SubcomposeAsyncImage(
        model = model,
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        modifier = modifier,
        loading = { placeholder() },
        error = { placeholder() },
    )
}
