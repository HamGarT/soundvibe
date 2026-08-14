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
 * The top block of Home: the wordmark on the left, the settings gear and account avatar on
 * the right.
 *
 * It used to carry the app's only navigation — text links to Songs, Playlists and Top. Those
 * moved to [com.hamgar.soundvibe.core.designsystem.component.BottomNavBar], because sitting
 * here they existed on Home alone: from Songs the only way to Playlists was back through
 * Home first. Top songs kept its way in through Home's own section for it, which is a
 * better door anyway — it shows the ranking rather than just naming it.
 *
 * The standing headline that used to live here is gone too — Home now leads with the track
 * you were last on ([ContinueListening]), so a fixed slogan above it would be a second
 * headline competing with the real one.
 */
@Composable
fun HomeTopBar(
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
        // The wordmark takes the space the links used to, so the gear and avatar stay put
        // rather than sliding left onto the screen's centre line.
        SectionLabel(
            "SOUNDVIBE",
            color = SoundvibeColors.TextSecondary,
            modifier = Modifier.weight(1f),
        )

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
