package com.hamgar.soundvibe.core.designsystem.component

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors

/** One turn of the mark while a refresh is running. */
private const val SpinMillis = 900

/**
 * How far the mark turns across a full pull, in degrees.
 *
 * Half a turn: enough that the glyph is visibly *winding up* as the finger travels, without it
 * having spun through a whole revolution before the gesture has even been committed to — which
 * would make releasing feel like it interrupted something.
 */
private const val PullDegrees = 180f

/**
 * Pull down to reload, with the app's own mark in the circle.
 *
 * Wraps Material's [PullToRefreshBox], which owns the gesture, the nested-scroll plumbing and
 * the indicator's travel; only the thing inside the circle is ours. Rebuilding the gesture by
 * hand would mean re-deriving how a pull interacts with a list that is already scrolled, with
 * a fling in progress, or with a nested horizontal scroller — all of it solved here.
 *
 * The mark winds as the finger travels ([PullDegrees]) and then spins while the work runs, so
 * the gesture and the wait read as one continuous motion rather than as a pull followed by an
 * unrelated spinner. It also fades and grows in on the way down: at rest the indicator is
 * clipped away above the content, and something that arrives at full weight the instant it
 * appears looks like it was dropped there.
 *
 * [content] must be a scrolling layout — a `LazyColumn` or a `verticalScroll` column — since
 * that is what the gesture attaches to.
 */
@Composable
fun RefreshBox(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val state = rememberPullToRefreshState()

    val spin = rememberInfiniteTransition(label = "refresh-spin")
    val turn by spin.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(SpinMillis, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "refresh-turn",
    )

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier,
        state = state,
        enabled = enabled,
        indicator = {
            PullToRefreshDefaults.IndicatorBox(
                state = state,
                isRefreshing = isRefreshing,
                modifier = Modifier.align(Alignment.TopCenter),
                // The page's own raised surface rather than Material's container colour, which
                // is derived from a scheme this app only half uses.
                containerColor = SoundvibeColors.Surface,
                elevation = 3.dp,
            ) {
                // Past the threshold the mark stops turning and simply holds, so there is a
                // moment of stillness that says "let go now".
                val pull = state.distanceFraction.coerceIn(0f, 1f)

                RefreshGlyph(
                    size = 19.dp,
                    color = if (isRefreshing || pull >= 1f) {
                        SoundvibeColors.Accent
                    } else {
                        SoundvibeColors.TextSecondary
                    },
                    modifier = Modifier.graphicsLayer {
                        rotationZ = if (isRefreshing) turn else pull * PullDegrees
                        // Never fully transparent while refreshing: the pull fraction settles
                        // at the threshold, but a refresh that outlives the gesture must not
                        // leave an empty circle behind.
                        alpha = if (isRefreshing) 1f else pull
                        val scale = if (isRefreshing) 1f else 0.6f + pull * 0.4f
                        scaleX = scale
                        scaleY = scale
                    },
                )
            }
        },
        content = content,
    )
}
