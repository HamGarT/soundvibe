package com.hamgar.soundvibe.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

/**
 * The dim behind a sheet or a dialog: a wash of black that dismisses what it covers when
 * tapped.
 *
 * **One component for what used to be eight copies.** Every sheet in the app opened with its
 * own `Box(background(Color.Black.copy(alpha = …)).clickable(onDismiss))`, at three different
 * alphas, which is how the dialogs came to sit a little darker than the sheets for no reason
 * anybody chose. Now there is one place to change what a modal does to the screen behind it.
 *
 * **No grain here, in any mode.** It was drawn on this surface once, on the argument that a
 * dim is background — but a modal's dim is not the app's page, it is part of the modal, and
 * the texture read as belonging to the sheet rather than to the app behind it. It showed
 * through the sheet's own drop shadow as well, which put a speckled halo around the one thing
 * on screen that is supposed to look lifted off the page.
 *
 * Under [FilmGrainScope.EVERYWHERE] the root still lays it over everything including this, and
 * there is nothing to do here either way.
 */
@Composable
fun ScrimBackdrop(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    alpha: Float = 0.55f,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = alpha))
            .clickable(
                // No ripple: a circle blooming out of the middle of a scrim reads as the dim
                // itself being a button.
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
    )
}
