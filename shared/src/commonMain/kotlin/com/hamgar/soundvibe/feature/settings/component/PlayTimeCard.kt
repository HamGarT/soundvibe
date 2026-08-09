package com.hamgar.soundvibe.feature.settings.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.feature.settings.PlayTimeUiState

private val ChartHeight = 74.dp

/** Shortest a column is ever drawn, so a day with no plays still reads as a day rather than
 *  a gap in the chart. */
private val MinBarHeight = 3.dp

/**
 * The weekly listening card: total hours, a column per day, and three summary figures.
 *
 * The chart is laid out with weighted [Row] children rather than drawn on a [Canvas] — the
 * columns need a text label underneath each one, which measured text handles for free and a
 * canvas would have to position by hand.
 */
@Composable
internal fun PlayTimeCard(
    playTime: PlayTimeUiState,
    modifier: Modifier = Modifier,
    accent: Color = SoundvibeColors.Accent,
    /** No [com.hamgar.soundvibe.domain.model.StatsPeriod] covers all time, so the figure has
     *  no source yet and the card shows an em dash rather than inventing one. */
    allTime: String = "—",
) {
    RaisedCard(
        modifier = modifier,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 18.dp,
            bottom = 16.dp,
        ),
    ) {
        Column {
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = playTime.weekTotal,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 30.sp,
                        lineHeight = 32.sp,
                        letterSpacing = (-0.9).sp,
                    ),
                    color = SettingsText,
                )
                Text(
                    text = "this week",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                    color = SettingsMuted,
                    modifier = Modifier.padding(bottom = 3.dp),
                )
            }

            WeekChart(
                playTime = playTime,
                accent = accent,
                modifier = Modifier.padding(top = 18.dp),
            )

            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 18.dp)
                    .height(1.dp)
                    .background(SoundvibeColors.Overlay.copy(alpha = 0.08f)),
            )

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                SummaryFigure(label = "DAILY AVG", value = playTime.dailyAverage)
                SummaryFigure(label = "TRACKS", value = playTime.trackCount.toString())
                SummaryFigure(label = "ALL TIME", value = allTime)
            }
        }
    }
}

@Composable
private fun WeekChart(
    playTime: PlayTimeUiState,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val peak = playTime.peakPlayCount
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        playTime.buckets.forEach { bucket ->
            val fraction = bucket.playCount.toFloat() / peak
            // The busiest day carries the accent; the rest stay neutral so the peak is
            // findable at a glance without reading any labels.
            val isPeak = bucket.playCount == peak && bucket.playCount > 0
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height((ChartHeight * fraction).coerceAtLeast(MinBarHeight))
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (isPeak) accent else SoundvibeColors.Overlay.copy(alpha = 0.14f)),
                )
                Text(
                    text = bucket.label,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 0.sp),
                    color = Color(0xFF6C6C76),
                )
            }
        }
    }
}

@Composable
private fun SummaryFigure(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 1.3.sp),
            color = SettingsCaption,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            color = SettingsText,
            modifier = Modifier.padding(top = 5.dp),
        )
    }
}
