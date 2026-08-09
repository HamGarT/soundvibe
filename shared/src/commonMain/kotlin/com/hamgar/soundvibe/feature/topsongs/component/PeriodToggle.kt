package com.hamgar.soundvibe.feature.topsongs.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.domain.model.StatsPeriod

/** Daily / Weekly / Monthly, as one inset segmented control. */
@Composable
fun PeriodToggle(
    selected: StatsPeriod,
    onSelected: (StatsPeriod) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(SoundvibeColors.Overlay.copy(alpha = 0.06f), RoundedCornerShape(14.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        StatsPeriod.entries.forEach { period ->
            val isSelected = period == selected
            Text(
                text = period.name.lowercase().replaceFirstChar(Char::uppercase),
                style = MaterialTheme.typography.titleSmall,
                color = if (isSelected) SoundvibeColors.TextPrimary else SoundvibeColors.TextSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .weight(1f)
                    .background(
                        color = if (isSelected) {
                            SoundvibeColors.Overlay.copy(alpha = 0.10f)
                        } else {
                            Color.Transparent
                        },
                        shape = RoundedCornerShape(11.dp),
                    )
                    .clickable { onSelected(period) }
                    .padding(vertical = 9.dp),
            )
        }
    }
}
