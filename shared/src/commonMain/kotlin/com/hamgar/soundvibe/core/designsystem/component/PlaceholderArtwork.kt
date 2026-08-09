package com.hamgar.soundvibe.core.designsystem.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import kotlin.math.absoluteValue

/**
 * Picks a stable placeholder tint for artwork that has no image yet, so a given playlist or
 * friend keeps the same colour across recompositions and app launches (a random colour would
 * flicker on every scroll). Hashing the id — not the list position — is what makes it stable
 * when the list reorders.
 *
 * Composable because the palette now comes from the theme rather than from constants; the
 * chosen *index* is still a pure function of the id, so a track keeps its slot when the
 * scheme changes and simply picks up the new scheme's colour for that slot.
 *
 * Replace the call site, not this function, once real cover art loads.
 */
@Composable
@ReadOnlyComposable
fun placeholderArtworkColor(id: String, palette: List<Color> = SoundvibeColors.CrateTints): Color =
    palette[(id.hashCode().absoluteValue) % palette.size]

@Composable
@ReadOnlyComposable
fun placeholderAvatarColor(id: String): Color =
    placeholderArtworkColor(id, SoundvibeColors.AvatarTints)
