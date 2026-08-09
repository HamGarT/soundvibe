package com.hamgar.soundvibe.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors

/**
 * A frosted-glass panel: a translucent pane that picks up whatever it is sitting on, lit along
 * its top edge.
 *
 * **No backdrop blur, deliberately.** Blur is what sells glass over busy content, but this
 * card sits on the page background and the ambient wash — both smooth gradients with no
 * high-frequency detail. Blurring a smooth gradient returns the same gradient, so the effect
 * would cost a captured graphics layer per frame and change nothing on screen. If one of these
 * is ever placed over artwork or a list, that is the point to reach for a real backdrop blur,
 * which on Compose Multiplatform means capturing the content behind into a `GraphicsLayer`
 * rather than [androidx.compose.ui.draw.blur], which blurs a composable's *own* content.
 *
 * What actually reads as glass here is the pair of gradients: the pane is more opaque at the
 * top than the bottom, and its rim catches noticeably more light at the top than at the
 * bottom. A flat fill with a flat border reads as a plain panel no matter how translucent it
 * is — the variation across the surface is the whole effect.
 *
 * Distinct from [SoundvibeCard], which is an opaque surface with a hairline. Use that for
 * content that must stay legible anywhere, and this where the card is meant to sit *in* the
 * glow rather than on top of it.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    cornerRadius: Dp = 16.dp,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    val tint = SoundvibeColors.Overlay

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(tint.copy(alpha = 0.10f), tint.copy(alpha = 0.03f)),
                ),
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    listOf(tint.copy(alpha = 0.22f), tint.copy(alpha = 0.05f)),
                ),
                shape = shape,
            )
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(contentPadding),
        content = content,
    )
}
