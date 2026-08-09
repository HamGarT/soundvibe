package com.hamgar.soundvibe.feature.topsongs.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.domain.model.PlayBucket

private val ChartHeight = 74.dp
private val LabelGap = 7.dp

/**
 * Plays per column across the selected period.
 *
 * Bars are scaled against the busiest column rather than an absolute play count, so the shape
 * of a quiet week still reads. The peak takes the accent — with a relative scale, marking
 * what "full height" means is the difference between a chart and a row of decoration.
 *
 * A zero-play column keeps a 2dp stub so the axis stays legible instead of showing a gap.
 */
@Composable
fun PlayBarChart(
    buckets: List<PlayBucket>,
    modifier: Modifier = Modifier,
) {
    if (buckets.isEmpty()) return

    val peak = buckets.maxOf { it.playCount }

    Row(
        modifier = modifier.fillMaxWidth().height(ChartHeight),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        buckets.forEach { bucket ->
            Column(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                verticalArrangement = Arrangement.Bottom,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val fraction = if (peak == 0) 0f else bucket.playCount.toFloat() / peak
                val isPeak = peak > 0 && bucket.playCount == peak

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = true),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(fraction.coerceAtLeast(0.03f))
                            .background(
                                color = if (isPeak) {
                                    SoundvibeColors.Accent
                                } else {
                                    SoundvibeColors.Overlay.copy(alpha = 0.14f)
                                },
                                shape = RoundedCornerShape(4.dp),
                            ),
                    )
                }

                Text(
                    text = bucket.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = SoundvibeColors.TextMuted,
                    modifier = Modifier.padding(top = LabelGap),
                )
            }
        }
    }
}
