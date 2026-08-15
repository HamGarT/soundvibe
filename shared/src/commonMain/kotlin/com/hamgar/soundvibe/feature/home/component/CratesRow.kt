package com.hamgar.soundvibe.feature.home.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hamgar.soundvibe.core.designsystem.component.placeholderArtworkColor
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.core.designsystem.theme.TintPaper
import com.hamgar.soundvibe.core.designsystem.theme.readableOn
import com.hamgar.soundvibe.domain.model.Playlist

/** Wide enough that a name reads as cover lettering, narrow enough that the third tile peeks. */
private val TileWidth = 160.dp

/** Slightly taller than square, matching [CratesGrid] — `aspect-ratio: 1 / 1.05`. */
private const val TileAspectRatio = 1f / 1.05f

/**
 * Playlists ("crates") as a horizontally scrolling row.
 *
 * The tiles keep [CratesGrid]'s colour rule — the first is the flat accent, the rest are steps of
 * the page background hashed off the playlist id — so the section still opens on the user's
 * colour rather than scattering it. What changes is the shape: two and a bit tiles on screen with
 * the next one cut by the edge, which is what says there is more to the side.
 *
 * Butted together and running off both edges: square corners, no gaps, no margin. The tiles are
 * one continuous strip of colour rather than a set of cards laid on the page, and the tile the
 * screen edge cuts in half is what says the strip carries on.
 *
 * Shows however many crates it is given rather than padding to a fixed four. A row has no shape
 * to hold — the grid needed a fixed cell count because an odd number left a hole in it, and a
 * short row is just a short row. The cap itself still lives in `HomeUiState.visibleCrates`.
 *
 * A [LazyRow] nested in Home's `LazyColumn` is fine: the error is nesting two lazy lists on the
 * *same* axis, and these cross.
 */
@Composable
fun CratesRow(
    crates: List<Playlist>,
    onCrateClick: (Playlist) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(modifier = modifier.fillMaxWidth()) {
        items(crates, key = { it.id }) { crate ->
            CrateCard(
                crate = crate,
                // Position, not a hash: the accent is the user's choice, and burying it on
                // whichever tile happened to hash to it would waste it.
                isLead = crate.id == crates.first().id,
                onClick = { onCrateClick(crate) },
            )
        }
    }
}

@Composable
private fun CrateCard(
    crate: Playlist,
    isLead: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tint = if (isLead) SoundvibeColors.Accent else placeholderArtworkColor(crate.id)

    // The light scheme's accent tile takes paper on request rather than the colour readableOn()
    // would pick — see the same call in CratesGrid, which explains what that costs.
    val leadOnLight = isLead && !SoundvibeColors.IsDark
    val onTint = if (leadOnLight) TintPaper else readableOn(tint)

    Box(
        modifier = modifier
            .width(TileWidth)
            .aspectRatio(TileAspectRatio)
            .background(tint)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
    ) {
        Text(
            text = "${crate.trackCount} tracks",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
            // Full strength on the light accent tile, where the text has no contrast to spare.
            color = if (leadOnLight) onTint else onTint.copy(alpha = 0.7f),
            modifier = Modifier.align(Alignment.TopStart),
        )
        Text(
            text = crate.name,
            // A step down from the grid's 26sp: the tile is narrower here, and at 26sp a
            // two-word name broke to three lines and clipped.
            style = MaterialTheme.typography.displaySmall.copy(
                fontSize = 22.sp,
                lineHeight = 23.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.66).sp,
            ),
            color = onTint,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.BottomStart),
        )
    }
}
