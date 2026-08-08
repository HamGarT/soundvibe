package com.hamgar.soundvibe.feature.home.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hamgar.soundvibe.core.designsystem.component.SectionLabel
import com.hamgar.soundvibe.core.designsystem.component.SunGlyph
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors

/**
 * The nav row across the top of Home: three text destinations on the left, the theme toggle
 * and the account avatar on the right.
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
    onToggleTheme: () -> Unit,
    onOpenProfile: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            SectionLabel("Songs", modifier = Modifier.clickable(onClick = onOpenSongs))
            SectionLabel("Playlists", modifier = Modifier.clickable(onClick = onOpenPlaylists))
            SectionLabel("Top", modifier = Modifier.clickable(onClick = onOpenTopSongs))
        }

        Spacer(modifier = Modifier.weight(1f))

        Box(
            modifier = Modifier
                .size(44.dp)
                .background(SoundvibeColors.Surface, CircleShape)
                .border(1.dp, SoundvibeColors.Hairline, CircleShape)
                .clickable(onClick = onToggleTheme),
            contentAlignment = Alignment.Center,
        ) {
            SunGlyph(size = 20.dp)
        }

        Spacer(modifier = Modifier.size(12.dp))

        // Account avatar. A flat tint until there is a signed-in user with a real image.
        Box(
            modifier = Modifier
                .size(44.dp)
                .background(SoundvibeColors.SurfaceElevated, CircleShape)
                .clickable(onClick = onOpenProfile),
        )
    }
}
