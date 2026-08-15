package com.hamgar.soundvibe.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors

/**
 * The persistent transport, pinned above the bottom of every screen except the full player.
 *
 * It floats with a margin rather than spanning edge-to-edge so the page behind it stays
 * visibly continuous — the design treats it as a hovering remote, not a docked toolbar. That
 * includes clearing the navigation bar underneath it: the two are separate objects that happen
 * to be near each other, and touching, they read as one panel with a compartment in it.
 */
@Composable
fun MiniPlayerBar(
    title: String,
    artist: String,
    isPlaying: Boolean,
    onTogglePlayPause: () -> Unit,
    modifier: Modifier = Modifier,
    artworkUri: String? = null,
    onClick: () -> Unit = {},
) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            // Horizontal only, for the display cutout in landscape. The bottom is the caller's
            // job now: this floats over the content, positioned clear of whatever sits at the
            // bottom of the screen, and taking the inset here as well would push it up by a
            // navigation bar's height on top of that. See LocalMiniPlayerInset.
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            // Clear of the bar below rather than snug against it. Snug, the two read as one
            // block and this looked like a compartment inside the navigation bar's opaque
            // surface; the gap is what lets the page show between them and puts this back to
            // being a thing of its own hovering over the page.
            .padding(horizontal = 10.dp, vertical = 10.dp)
            .clip(shape)
            // Solid, and the accent's own deep tone rather than a wash of the page. Translucent,
            // the bar took on whatever it happened to be over — which meant it read as a hole in
            // the page on a busy stretch and as nothing at all on a plain one. An opaque fill in
            // a colour that belongs to the app is the same object everywhere it goes.
            //
            // [SoundvibeColorScheme.accentContainer] is the accent at container weight: the
            // swatch darkened well past text range on the dark scheme, and its pale counterpart
            // on the light one, so this stays a surface rather than becoming a button.
            .background(SoundvibeColors.AccentContainer)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ArtworkImage(model = artworkUri, size = 40.dp, cornerRadius = 8.dp)

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = SoundvibeColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = artist,
                style = MaterialTheme.typography.bodySmall,
                color = SoundvibeColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Box(
            modifier = Modifier
                .size(34.dp)
                .border(1.6.dp, SoundvibeColors.Overlay.copy(alpha = 0.55f), CircleShape)
                .clickable(onClick = onTogglePlayPause),
            contentAlignment = Alignment.Center,
        ) {
            PlayPauseGlyph(isPlaying = isPlaying, size = 13.dp)
        }
    }
}
