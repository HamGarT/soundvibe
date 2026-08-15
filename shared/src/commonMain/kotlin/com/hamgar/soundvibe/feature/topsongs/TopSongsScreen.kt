package com.hamgar.soundvibe.feature.topsongs

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hamgar.soundvibe.core.common.formatListeningTime
import com.hamgar.soundvibe.core.designsystem.component.LocalMiniPlayerInset
import com.hamgar.soundvibe.core.designsystem.component.ScreenHeader
import com.hamgar.soundvibe.core.designsystem.component.SectionLabel
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.domain.model.StatsPeriod
import com.hamgar.soundvibe.feature.topsongs.component.PeriodToggle
import com.hamgar.soundvibe.feature.topsongs.component.PlayBarChart
import com.hamgar.soundvibe.feature.topsongs.component.RankedSongRow
import org.koin.compose.viewmodel.koinViewModel

private val PageMargin = 22.dp

@Composable
fun TopSongsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TopSongsViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val summary = uiState.summary

    Column(modifier = modifier.fillMaxSize()) {
        ScreenHeader(title = "Top songs", onBack = onBack)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = 16.dp,
                // Room for the floating transport drawn over this list.
                bottom = 24.dp + LocalMiniPlayerInset.current,
            ),
        ) {
            item {
                PeriodToggle(
                    selected = uiState.period,
                    onSelected = viewModel::onPeriodSelected,
                    modifier = Modifier.padding(horizontal = PageMargin),
                )
            }

            item {
                StatsHeadline(
                    totalPlays = summary.totalPlays,
                    totalListeningMs = summary.totalListeningMs,
                    period = uiState.period,
                    modifier = Modifier
                        .padding(horizontal = PageMargin)
                        .padding(top = 24.dp),
                )
            }

            item {
                PlayBarChart(
                    buckets = summary.buckets,
                    modifier = Modifier
                        .padding(horizontal = PageMargin)
                        .padding(top = 22.dp, bottom = 6.dp),
                )
            }

            item {
                SectionLabel(
                    text = "Ranked",
                    modifier = Modifier
                        .padding(horizontal = PageMargin)
                        .padding(top = 26.dp, bottom = 4.dp),
                )
            }

            if (summary.ranked.isEmpty()) {
                item {
                    Text(
                        text = "Nothing played in this window yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SoundvibeColors.TextSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 40.dp),
                    )
                }
            } else {
                itemsIndexed(summary.ranked, key = { _, stats -> stats.song.id }) { index, stats ->
                    Column(modifier = Modifier.padding(horizontal = PageMargin)) {
                        RankedSongRow(
                            rank = index + 1,
                            stats = stats,
                            onClick = { viewModel.onSongClick(stats.song) },
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(SoundvibeColors.Overlay.copy(alpha = 0.07f)),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatsHeadline(
    totalPlays: Int,
    totalListeningMs: Long,
    period: StatsPeriod,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            Text(
                text = totalPlays.toString(),
                style = MaterialTheme.typography.displaySmall.copy(fontSize = 29.sp),
                color = SoundvibeColors.TextPrimary,
            )
            Text(
                text = "plays ${period.windowLabel()}",
                style = MaterialTheme.typography.bodySmall,
                color = SoundvibeColors.TextSecondary,
                modifier = Modifier.padding(bottom = 4.dp),
            )
        }
        SectionLabel(
            text = "${formatListeningTime(totalListeningMs)} on the platter",
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

/** Reads as the tail of "N plays …", so it names the window the chart is showing. */
private fun StatsPeriod.windowLabel(): String = when (this) {
    StatsPeriod.DAILY -> "today"
    StatsPeriod.WEEKLY -> "this week"
    StatsPeriod.MONTHLY -> "this month"
}
