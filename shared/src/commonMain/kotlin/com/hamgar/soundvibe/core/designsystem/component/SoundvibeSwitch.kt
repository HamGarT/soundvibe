package com.hamgar.soundvibe.core.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors

/**
 * The app's on/off switch: a 44×26 pill with a 20dp thumb, both colours animated.
 *
 * Hand-drawn rather than Material's `Switch`, whose thumb carries an elevation shadow and a
 * ripple-sized touch halo the design's flat pill does not have — overriding those is more work
 * than drawing two rounded boxes.
 *
 * It lives here rather than in a feature because three screens now draw the same control:
 * Settings, Advanced appearance and the equaliser. Keeping a copy per feature meant the
 * animation timings had already started to drift apart.
 */
@Composable
fun SoundvibeSwitch(
    checked: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = SoundvibeColors.Accent,
) {
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 21.dp else 3.dp,
        animationSpec = tween(180),
        label = "switch-thumb",
    )
    val track by animateColorAsState(
        targetValue = if (checked) accent else SoundvibeColors.Overlay.copy(alpha = 0.12f),
        animationSpec = tween(180),
        label = "switch-track",
    )
    Box(
        modifier = modifier
            .size(width = 44.dp, height = 26.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(track)
            .clickable(onClick = onToggle),
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset, y = 3.dp)
                .size(20.dp)
                .clip(CircleShape)
                .background(SoundvibeColors.TextPrimary),
        )
    }
}
