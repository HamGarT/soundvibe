package com.hamgar.soundvibe.feature.home.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.hamgar.soundvibe.core.designsystem.component.SectionLabel
import com.hamgar.soundvibe.core.designsystem.component.SettingsGlyph
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors

private val ActionSize = 40.dp

/**
 * The top block of Home: three text destinations on the left, the settings gear and account
 * avatar on the right.
 *
 * The standing headline that used to live here is gone — Home now leads with the track you
 * were last on ([ContinueListening]), so a fixed slogan above it would be a second headline
 * competing with the real one.
 *
 * Destinations are letterspaced labels rather than `TextButton`s so they sit flush with the
 * screen's left margin — Material's button insets would push them inward and break the
 * alignment with everything below.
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
        // Centred, not top-aligned. The design's `align-items:flex-start` dates from when the
        // headline sat in this row and gave it something to align against; with only a single
        // line of labels left, top-alignment strands them against the top of the 40dp circles.
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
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
