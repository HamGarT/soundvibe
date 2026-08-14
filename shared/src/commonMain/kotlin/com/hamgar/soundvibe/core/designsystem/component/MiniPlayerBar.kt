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
 * visibly continuous — the design treats it as a hovering remote, not a docked toolbar.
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
    /**
     * Whether to hold itself clear of the gesture pill.
     *
     * False when a nav bar sits underneath, because that one takes the inset instead. With both
     * taking it the bar floated a whole navigation-bar height above its neighbour, which is
     * where the gap between them came from.
     */
    insetBottom: Boolean = true,
) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            // Consumed here rather than by the Scaffold: a Scaffold insets its *content*, not
            // the bars, so a bar composable has to keep itself clear of the gesture pill or
            // navigation buttons. Horizontal too, for the cutout in landscape.
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(
                    if (insetBottom) WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom
                    else WindowInsetsSides.Horizontal,
                ),
            )
            // Snug against the bar below when there is one: the two read as one block, and the
            // 10dp that separated them was measured back when this floated alone.
            .padding(
                start = 16.dp,
                end = 16.dp,
                top = 10.dp,
                bottom = if (insetBottom) 10.dp else 4.dp,
            )
            .clip(shape)
            .background(SoundvibeColors.Overlay.copy(alpha = 0.07f))
            // The bar floats over the page rather than sitting on a card, and a 7% wash alone
            // gives it no edge to speak of on a white background. The hairline is what keeps
            // it reading as a distinct surface in both schemes.
            .border(1.dp, SoundvibeColors.Hairline, shape)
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
