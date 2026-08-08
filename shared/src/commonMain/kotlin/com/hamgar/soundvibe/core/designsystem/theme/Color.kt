package com.hamgar.soundvibe.core.designsystem.theme

import androidx.compose.ui.graphics.Color

/**
 * The dark palette.
 *
 * Most of these map onto the Material scheme in [SoundvibeTheme] and should be read from
 * `MaterialTheme.colorScheme`. This object exists for the handful that Material has no slot
 * for — [TextMuted] (the letterspaced section labels, a third text level below
 * `onSurfaceVariant`) and the placeholder artwork tints.
 *
 * Surfaces sit only a few points above the background: the design separates cards by a soft
 * [Hairline] border and a large radius rather than by strong contrast. Pushing them further
 * apart makes the layout read as flat stacked panels instead of hardware.
 */
object SoundvibeColors {
    val Ink = Color(0xFF08080C)              // page background, below the glow
    val InkGlow = Color(0xFF241B42)          // purple ambient glow, top of the page
    val Surface = Color(0xFF161619)          // cards
    val SurfaceElevated = Color(0xFF1E1E23)  // mini player, pressed states
    val Hairline = Color(0xFF26262C)         // 1dp card borders

    val Accent = Color(0xFFA78BFA)           // "ALL FRIENDS", TOP SONGS label, online dots
    val AccentContainer = Color(0xFF2A2148)

    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFF8B8B93)    // artist lines, values
    val TextMuted = Color(0xFF6B6B74)        // letterspaced section labels

    /**
     * Placeholder artwork tints, chosen by hashing an id — see
     * [com.hamgar.soundvibe.core.designsystem.component.placeholderArtworkColor]. Real cover
     * art replaces these once the drag-and-drop slots in the design spec are wired up.
     */
    val AvatarTints = listOf(
        Color(0xFF3D4A63),
        Color(0xFF5A4459),
        Color(0xFF3E5C48),
        Color(0xFF6B4A35),
        Color(0xFF44405E),
        Color(0xFF4A5A5C),
    )

    val CrateTints = listOf(
        Color(0xFF3A3A3E),
        Color(0xFFA8BDB0),
        Color(0xFFC4A484),
        Color(0xFF7E8AA3),
        Color(0xFFB0A0B8),
        Color(0xFF8C9A7E),
    )
}
