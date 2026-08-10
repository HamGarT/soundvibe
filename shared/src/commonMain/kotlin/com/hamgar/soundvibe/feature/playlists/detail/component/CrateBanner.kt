package com.hamgar.soundvibe.feature.playlists.detail.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.hamgar.soundvibe.core.designsystem.component.diagonalStripes
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors

private val BannerHeight = 132.dp

/** The same 14dp bands as the deck sleeves on Home, so the two read as the same material. */
private val BandWidth = 14.dp

// Three sleeves seen edge-on. Fixed rather than themed, for the reason the deck's are: this is
// stand-in cover art, not a surface, and it should not shift when the scheme does. The lead
// sleeve is the exception — it carries the accent, which is what ties the crate to the app.
private val MidBase = Color(0xFF1A1A20)
private val MidStripe = Color(0xFF3A3A42)
private val OuterBase = Color(0xFF6C665E)
private val OuterStripe = Color(0xFFEFECE5)

/**
 * The full-bleed strip under a crate's title: three striped panels at different widths,
 * reading as records stood up in a crate rather than as one cover.
 *
 * Full-bleed while the text above holds the page margin — the same trick the deck on Home
 * plays, and the reason the panels are weights rather than fixed widths.
 */
@Composable
fun CrateBanner(modifier: Modifier = Modifier) {
    Row(modifier = modifier.fillMaxWidth().height(BannerHeight)) {
        Sleeve(weight = 0.46f, base = SoundvibeColors.Ink, stripe = SoundvibeColors.Accent)
        Sleeve(weight = 0.30f, base = MidBase, stripe = MidStripe)
        Sleeve(weight = 0.24f, base = OuterBase, stripe = OuterStripe)
    }
}

@Composable
private fun RowScope.Sleeve(weight: Float, base: Color, stripe: Color) {
    Box(
        modifier = Modifier
            .weight(weight)
            .fillMaxHeight()
            .diagonalStripes(base = base, stripe = stripe, bandWidth = BandWidth),
    )
}
