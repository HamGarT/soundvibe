package com.hamgar.soundvibe.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors

/**
 * A user-chosen photograph behind the whole app, dimmed toward the page colour.
 *
 * Drawn at the root under a transparent Scaffold, so it stays put while content scrolls over
 * it — the same placement the ambient glow uses, and the two are mutually exclusive: a wash
 * built to diffuse into flat ink reads as a stain over a photograph, so `App` paints one or
 * the other, never both.
 *
 * **The scrim dims toward [SoundvibeColors.Page], not toward black.** On the light
 * scheme the page is white, and a black veil there would not be "less image", it would be a
 * different and much darker theme. Tinting toward whichever page is in force means the slider
 * runs from the photograph to the app as it looks with no image at all, in both directions.
 *
 * A user-chosen background colour replaces [SoundvibeColors.Page] in the theme, so it arrives
 * here without this having to be told about it. It carries no alpha of its own — [scrimPercent]
 * is still the only strength control, so the two remain one dial and one colour.
 *
 * Surfaces are left opaque on purpose for now: cards therefore cover the image wherever they
 * fall, and it shows through the margins and the gaps between sections.
 *
 * **The frosting is the image's, not the app's.** [frostedStrength] blurs the photograph and
 * nothing else — the scrim then washes the result toward the page colour, and blur plus wash in
 * that order is what frosted glass is. Reversed it would achieve nothing: a flat fill blurs to
 * itself.
 */
@Composable
fun BackgroundImage(
    path: String,
    /** 0..100, as stored in `AppSettings.backgroundScrim`. */
    scrimPercent: Int,
    modifier: Modifier = Modifier,
    /**
     * 0..100, as stored in `AppSettings.frostedGlass` and `frostedGlassStrength`; 0 leaves the
     * photograph sharp — see [frostedGlass].
     */
    frostedStrength: Int = 0,
) {
    Box(modifier = modifier.fillMaxSize()) {
        AsyncImage(
            // Given a `file://` URL rather than a bare path: Coil resolves a string through
            // its URI parser, and a Windows-or-POSIX path with no scheme is not one.
            model = "file://$path",
            contentDescription = null,
            contentScale = ContentScale.Crop,
            // On the image and not on the Box around it, so the scrim below stays out of the
            // blur. Crop already fills the bounds, so there is no transparent margin for the
            // blur to pull in at the edges.
            modifier = Modifier
                .fillMaxSize()
                .frostedGlass(enabled = frostedStrength > 0, strength = frostedStrength),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(SoundvibeColors.Page.copy(alpha = scrimPercent / 100f)),
        )
    }
}
