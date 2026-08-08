package com.hamgar.soundvibe.core.designsystem.theme

import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush

/**
 * Dark-only for now. The design spec mentions a light counterpart
 * ("Turntable Player v3.dc.html"); when it lands, this is where the scheme swaps — every
 * component reads from `MaterialTheme.colorScheme` or [SoundvibeColors] rather than
 * hard-coding hex values, so no component should need to change.
 */
private val SoundvibeDarkScheme = darkColorScheme(
    primary = SoundvibeColors.Accent,
    onPrimary = SoundvibeColors.Ink,
    primaryContainer = SoundvibeColors.AccentContainer,
    onPrimaryContainer = SoundvibeColors.TextPrimary,
    background = SoundvibeColors.Ink,
    onBackground = SoundvibeColors.TextPrimary,
    surface = SoundvibeColors.Surface,
    onSurface = SoundvibeColors.TextPrimary,
    surfaceVariant = SoundvibeColors.SurfaceElevated,
    onSurfaceVariant = SoundvibeColors.TextSecondary,
    secondaryContainer = SoundvibeColors.SurfaceElevated,
    onSecondaryContainer = SoundvibeColors.TextPrimary,
    outline = SoundvibeColors.Hairline,
    outlineVariant = SoundvibeColors.Hairline,
)

@Composable
fun SoundvibeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SoundvibeDarkScheme,
        typography = soundvibeTypography(),
        content = content,
    )
}

/**
 * The ambient purple wash behind the top of the page. Applied once at the app root rather
 * than per screen so it stays put while content scrolls under it.
 */
fun Modifier.ambientGlow(): Modifier = this.background(
    Brush.verticalGradient(
        // The glow is spent by ~45% down the page; the remaining stop keeps the rest flat ink.
        colorStops = arrayOf(
            0.0f to SoundvibeColors.InkGlow,
            0.45f to SoundvibeColors.Ink,
            1.0f to SoundvibeColors.Ink,
        ),
    ),
)
