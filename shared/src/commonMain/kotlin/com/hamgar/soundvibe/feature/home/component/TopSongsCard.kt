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
import com.hamgar.soundvibe.core.designsystem.component.GlassCard
import com.hamgar.soundvibe.core.designsystem.component.SectionLabel
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors

/** Shortcut into the Top songs screen. Deliberately shows no track names — it is a door, and
 *  listing titles here would duplicate the ranked list one tap away. */
@Composable
fun TopSongsCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassCard(
        modifier = modifier,
        onClick = onClick,
        // The design's 16px radius, against SoundvibeCard's 20 — this card is smaller and a
        // softer corner made it read as the same weight as the deck card above it.
        cornerRadius = 16.dp,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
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
