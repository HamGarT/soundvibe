package com.hamgar.soundvibe.feature.home.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors

/**
 * Shortcut into the Top songs screen, as a sibling of [ListeningNowRow] rather than the glass
 * card it used to be — the two sit directly against each other and reading as one pair of
 * doors is the point.
 *
 * Deliberately shows no track names: it is a door, and listing titles here would duplicate the
 * ranked list one tap away.
 */
@Composable
fun TopSongsRow(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showTopRule: Boolean = false,
) {
    HomeSummaryRow(
        onClick = onClick,
        modifier = modifier,
        showTopRule = showTopRule,
        leading = {
            // The same slot keeps both summary rows' text aligned.
            Box(modifier = Modifier.size(34.dp), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Outlined.BarChart,
                    contentDescription = null,
                    modifier = Modifier.size(26.dp),
                    tint = SoundvibeColors.TextSecondary,
                )
            }
        },
    ) {
        Text(
            text = "top songs",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
            color = SoundvibeColors.TextSecondary,
        )
        Text(
            text = "Your most played",
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.38).sp,
            ),
            color = SoundvibeColors.TextPrimary,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}
