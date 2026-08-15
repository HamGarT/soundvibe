package com.hamgar.soundvibe.feature.home.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hamgar.soundvibe.core.designsystem.component.DotMatrixVisualizer
import com.hamgar.soundvibe.core.designsystem.component.rememberSyntheticSpectrum
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors

/** The design's grey for the track: white at a tenth, which the light scheme inverts for us. */
private const val IdleTrackAlpha = 0.10f

/**
 * The level meter as a band of the page, and nothing else in it.
 *
 * Thin on purpose: it owns the stand-in signal and a height, and hands both to
 * [DotMatrixVisualizer]. Keeping those two here rather than at the call site means Home does not
 * have to know that the spectrum is synthetic — when a real one arrives, only this file changes.
 *
 * [height] is fixed rather than taken from anything inside, because nothing is inside. It is
 * chosen by eye, and the floor under it is that a bar needs enough rows to visibly climb —
 * around eight, below which the grid starts reading as a progress bar instead.
 *
 * Full-bleed, like the rows below it. The cells run off both edges rather than stopping at the
 * page margin, which is what stops the grid reading as a card with a pattern in it.
 */
@Composable
fun VisualizerPanel(
    isActive: Boolean,
    modifier: Modifier = Modifier,
    height: Dp = 180.dp,
) {
    val spectrum = rememberSyntheticSpectrum(isActive)

    // The unlit track shows only when nothing is playing. With the bars gone there is nothing
    // else in this band, and an empty strip of page reads as something that failed to load
    // rather than as a meter waiting for a signal; the grid says what the space is for.
    //
    // Faded rather than switched, and slowly: the bars take about a second to sink, so a track
    // that appeared the instant playback stopped would arrive under bars that were still on
    // their way down.
    val trackAlpha by animateFloatAsState(
        targetValue = if (isActive) 0f else IdleTrackAlpha,
        animationSpec = tween(durationMillis = 700),
        label = "visualizerTrack",
    )

    DotMatrixVisualizer(
        levels = spectrum::levels,
        peaks = spectrum::peaks,
        unlitColor = SoundvibeColors.Overlay.copy(alpha = trackAlpha),
        modifier = modifier.fillMaxWidth().height(height),
    )
}
