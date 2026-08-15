package com.hamgar.soundvibe.core.designsystem.component

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.dp

/**
 * How much room the floating [MiniPlayerBar] covers at the bottom of the screen, or zero when
 * there is nothing playing and no bar to clear.
 *
 * The bar is drawn *over* the page rather than in the `Scaffold`'s bottom bar slot, which is the
 * whole point of it — content passing behind translucent glass is what makes it read as glass,
 * and a bar that reserved its own strip would have nothing behind it but the page background.
 * The cost is that the layout no longer keeps content out from under it, so a scrolling screen
 * has to add this to the *bottom of its own scroll padding* to let the last row scroll clear.
 *
 * Padding, not an inset consumed by a modifier: `Modifier.padding` would shrink the viewport and
 * put the content back in front of the bar instead of behind it. It belongs on `contentPadding`
 * of the list, or on a trailing spacer in a `verticalScroll` column.
 *
 * A composition local rather than a parameter because it is read at the bottom of eight screens
 * and passed by none of them — every one would otherwise take a parameter purely to forward it.
 * Not `staticCompositionLocalOf`: the value changes whenever playback starts or stops, and the
 * static flavour reruns everything that reads it rather than only the readers.
 */
val LocalMiniPlayerInset = compositionLocalOf { 0.dp }
