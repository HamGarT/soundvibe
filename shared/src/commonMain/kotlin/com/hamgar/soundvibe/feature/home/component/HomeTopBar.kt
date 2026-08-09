package com.hamgar.soundvibe.feature.home.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hamgar.soundvibe.core.designsystem.component.SectionLabel
import com.hamgar.soundvibe.core.designsystem.component.SettingsGlyph
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors

private val ActionSize = 40.dp

/**
 * The whole top block of Home: three text destinations and the headline on the left, the
 * settings gear and account avatar on the right.
 *
 * The headline belongs *inside* this row rather than below it — the design aligns the two
 * circular actions to the top of the nav labels, and lets the headline wrap underneath them
 * in the leftover width. Laid out as a separate block it would instead be pushed below the
 * actions and run the full page width, which is what it used to do.
 *
 * Destinations are letterspaced labels rather than `TextButton`s so they sit flush with the
 * screen's left margin — Material's button insets would push them inward and break the
 * alignment with the headline underneath.
 */
@Composable
fun HomeTopBar(
    onOpenSongs: () -> Unit,
    onOpenPlaylists: () -> Unit,
    onOpenTopSongs: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenProfile: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                SectionLabel(
                    "Songs",
                    color = SoundvibeColors.TextSecondary,
                    modifier = Modifier.clickable(onClick = onOpenSongs),
                )
                SectionLabel(
                    "Playlists",
                    color = SoundvibeColors.TextSecondary,
                    modifier = Modifier.clickable(onClick = onOpenPlaylists),
                )
                SectionLabel(
                    "Top",
                    color = SoundvibeColors.TextSecondary,
                    modifier = Modifier.clickable(onClick = onOpenTopSongs),
                )
            }

            Text(
                text = "Put something\non the platter",
                // 31px / 800 / -.03em / 1.05, copied onto the display face rather than
                // changed in the type scale: displaySmall is the app's generic headline and
                // this size is specific to Home.
                style = MaterialTheme.typography.displaySmall.copy(
                    fontSize = 31.sp,
                    lineHeight = 33.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.93).sp,
                ),
                color = SoundvibeColors.TextPrimary,
                modifier = Modifier.padding(top = 9.dp),
            )
        }

        Box(
            modifier = Modifier
                .size(ActionSize)
                .background(SoundvibeColors.Overlay.copy(alpha = 0.06f), CircleShape)
                .border(1.dp, SoundvibeColors.Overlay.copy(alpha = 0.12f), CircleShape)
                .clickable(onClick = onOpenSettings),
            contentAlignment = Alignment.Center,
        ) {
            SettingsGlyph(size = 19.dp)
        }

        // Account avatar. A gradient stand-in until there is a signed-in user with a real
        // image; the design gives it the same lit-from-above treatment as the deck hardware.
        Box(
            modifier = Modifier
                .size(ActionSize)
                .background(
                    brush = Brush.verticalGradient(listOf(Color(0xFF33343B), Color(0xFF212128))),
                    shape = CircleShape,
                )
                .clickable(onClick = onOpenProfile),
        )
    }
}
