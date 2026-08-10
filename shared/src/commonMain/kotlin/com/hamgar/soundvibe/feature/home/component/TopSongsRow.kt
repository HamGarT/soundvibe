package com.hamgar.soundvibe.feature.home.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hamgar.soundvibe.core.designsystem.component.BarChartGlyph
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
            // Boxed to the same 34dp as the friend avatars so both rows put their text on the
            // same left edge; the bars are bottom-aligned inside it, standing on a floor.
            Box(modifier = Modifier.size(34.dp), contentAlignment = Alignment.BottomCenter) {
                BarChartGlyph(
                    width = 21.dp,
                    height = 32.dp,
                    barFractions = listOf(0.375f, 0.6875f, 1f),
                    barColors = listOf(
                        SoundvibeColors.Overlay.copy(alpha = 0.25f),
                        SoundvibeColors.Overlay.copy(alpha = 0.45f),
                    ),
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
