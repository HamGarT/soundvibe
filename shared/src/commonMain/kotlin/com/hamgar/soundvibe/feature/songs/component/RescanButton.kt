package com.hamgar.soundvibe.feature.songs.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors

/**
 * The rescan action at the foot of the list. The dashed outline marks it as an operation on
 * the library rather than an item in it.
 *
 * Drawn with a dash [PathEffect] because `Modifier.border` only strokes solid.
 */
@Composable
fun RescanButton(
    isRescanning: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val borderColor = SoundvibeColors.Overlay.copy(alpha = 0.18f)

    Text(
        text = if (isRescanning) "SCANNING…" else "RESCAN DEVICE",
        style = MaterialTheme.typography.labelSmall,
        color = SoundvibeColors.TextSecondary,
        textAlign = TextAlign.Center,
        modifier = modifier
            .fillMaxWidth()
            .drawBehind {
                drawRoundRect(
                    color = borderColor,
                    cornerRadius = CornerRadius(14.dp.toPx()),
                    style = Stroke(
                        width = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(
                            intervals = floatArrayOf(6.dp.toPx(), 5.dp.toPx()),
                        ),
                    ),
                )
            }
            .clickable(enabled = !isRescanning, onClick = onClick)
            .padding(vertical = 13.dp),
    )
}
