package com.hamgar.soundvibe.core.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.hamgar.soundvibe.domain.model.DisplayFont

/**
 * Two voices carry the whole design.
 *
 * **The display face** — headlines, track titles and body copy. This one is the user's
 * choice ([DisplayFont]); the scale below is identical whichever they pick, because all three
 * files carry the same four weights.
 *
 * **JetBrains Mono** — every section header and inline caption ("LISTENING NOW", "CRATES",
 * "18 TRACKS"), uppercased and widely tracked. The monospace advance plus that tracking is
 * the signature: it is what makes the UI read as hardware panel lettering rather than
 * ordinary app chrome, so it is fixed rather than selectable. Use
 * [Typography.labelMedium]/[Typography.labelSmall] verbatim rather than re-specifying the
 * family per screen.
 *
 * This is a `@Composable` function rather than a top-level `val` because resource-backed
 * [org.jetbrains.compose.resources.Font] is itself composable — the font bytes are loaded
 * through the resource system, so the families cannot be built at class-init time.
 */
@Composable
internal fun soundvibeTypography(displayFont: DisplayFont): Typography {
    val display = displayFamily(displayFont)
    val mono = jetBrainsMonoFamily()
    return remember(display, mono) { buildTypography(display, mono) }
}

private fun buildTypography(display: FontFamily, mono: FontFamily) = Typography(
    displaySmall = TextStyle(
        fontFamily = display,
        fontSize = 40.sp,
        lineHeight = 46.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.5).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = display,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.2).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = display,
        fontSize = 17.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Bold,
    ),
    titleSmall = TextStyle(
        fontFamily = display,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    bodyLarge = TextStyle(
        fontFamily = display,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal,
    ),
    bodyMedium = TextStyle(
        fontFamily = display,
        fontSize = 14.sp,
        lineHeight = 19.sp,
        fontWeight = FontWeight.Normal,
    ),
    bodySmall = TextStyle(
        fontFamily = display,
        fontSize = 13.sp,
        lineHeight = 17.sp,
        fontWeight = FontWeight.Normal,
    ),
    // The wide-tracked uppercase label. Callers pass already-uppercased text.
    labelMedium = TextStyle(
        fontFamily = mono,
        fontSize = 11.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 1.6.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = mono,
        fontSize = 10.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 1.2.sp,
    ),
)
