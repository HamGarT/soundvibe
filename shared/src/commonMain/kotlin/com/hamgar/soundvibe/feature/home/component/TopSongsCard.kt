package com.hamgar.soundvibe.feature.home.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hamgar.soundvibe.core.designsystem.component.BarChartGlyph
import com.hamgar.soundvibe.core.designsystem.component.SectionLabel
import com.hamgar.soundvibe.core.designsystem.component.SoundvibeCard
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors

/** Shortcut into the Top songs screen. Deliberately shows no track names — it is a door, and
 *  listing titles here would duplicate the ranked list one tap away. */
@Composable
fun TopSongsCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SoundvibeCard(
        modifier = modifier,
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                SectionLabel("Top songs", color = SoundvibeColors.Accent)
                Spacer(modifier = Modifier.size(6.dp))
                Text(
                    text = "Your most played",
                    style = MaterialTheme.typography.titleMedium,
                    color = SoundvibeColors.TextPrimary,
                )
            }
            BarChartGlyph()
        }
    }
}
