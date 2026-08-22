package com.hamgar.soundvibe.feature.home.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hamgar.soundvibe.core.designsystem.component.ArtworkFill
import com.hamgar.soundvibe.core.designsystem.component.coverGradient
import com.hamgar.soundvibe.core.designsystem.component.duotone
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.core.designsystem.theme.TintPaper
import com.hamgar.soundvibe.core.designsystem.theme.readableOn
import com.hamgar.soundvibe.domain.model.Playlist
import com.hamgar.soundvibe.domain.model.SongArtwork
import kotlin.math.absoluteValue

/** Wide enough that a name reads as cover lettering, narrow enough that the third tile peeks. */
private val TileWidth = 160.dp

/**
 * How far out of focus the lead tile's sleeve goes under the accent.
 *
 * Barely more than a breath on it. The sleeve stays legible — faces, lettering, the lot —
 * and only loses its edges, which is what separates a tile seen through glass from one that
 * is simply tinted. Double it and the picture starts to go; at four times it is gone
 * altogether and the tile is a swatch.
 *
 * Android 11 and below cannot blur at all: `Modifier.blur` is a no-op there, and the tile
 * quietly falls back to the plain fusion. Nothing to handle — the tint is the part that
 * carries the design.
 */
private val LeadFrost = 4.dp

/** Slightly taller than square, matching [CratesGrid] — `aspect-ratio: 1 / 1.05`. */
private const val TileAspectRatio = 1f / 1.05f

/**
 * Playlists ("crates") as a horizontally scrolling row.
 *
 * The tiles keep [CratesGrid]'s colour rule — the first is the accent, the rest are steps of the
 * page background hashed off the playlist id — so the section still opens on the user's colour
 * rather than scattering it. A crate with cover art is that same colour *through* the picture
 * rather than instead of it, so the rule survives the artwork. What changes is the shape: two
 * and a bit tiles on screen with the next one cut by the edge, which is what says there is more
 * to the side.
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
    covers: Map<String, SongArtwork>,
    onCrateClick: (Playlist) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = SoundvibeColors.CrateTints
    // Worked out for the row rather than per tile, because avoiding a repeat needs to know
    // what the tiles beside this one took — see [stepsFor].
    val steps = stepsFor(crates.drop(1).map(Playlist::id), palette.size)

    LazyRow(modifier = modifier.fillMaxWidth()) {
        itemsIndexed(crates, key = { _, crate -> crate.id }) { index, crate ->
            CrateCard(
                crate = crate,
                // A cover the user chose beats one the crate happens to start with.
                cover = crate.coverUri ?: covers[crate.id],
                // Position, not a hash: the accent is the user's choice, and burying it on
                // whichever tile happened to hash to it would waste it.
                isLead = index == 0,
                tint = if (index == 0) SoundvibeColors.Accent else palette[steps[index - 1]],
                onClick = { onCrateClick(crate) },
            )
        }
    }
}

/**
 * Which step of the tint palette each crate in the row takes.
 *
 * The hash picks, as it does everywhere else — that is what keeps a crate's colour the same
 * across launches and through a reorder. What is new here is that a step another tile in this
 * row has already taken moves on to the next one: five steps hashed over four tiles will
 * sooner or later deal the same one twice, and two neighbours a shade apart do not read as
 * two colours, they read as one tile that failed to paint.
 *
 * Walking forward by one is what makes the second choice a good one: the palette is
 * deliberately not a ramp — see `crateTints` — so its neighbours are the steps furthest from
 * each other in lightness.
 *
 * The first tile is not in this list. It takes the accent, and reserving a step for a tile
 * that never uses one would push the others around for nothing.
 */
private fun stepsFor(ids: List<String>, steps: Int): List<Int> {
    val taken = mutableSetOf<Int>()
    return ids.map { id ->
        var step = id.hashCode().absoluteValue % steps
        while (step in taken && taken.size < steps) step = (step + 1) % steps
        taken += step
        step
    }
}

@Composable
private fun CrateCard(
    crate: Playlist,
    cover: Any?,
    isLead: Boolean,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = SoundvibeColors.Accent

    // Two ways of putting a tile's colour on its picture, and the first tile gets the
    // louder one. The accent is mixed into the whole sleeve — it has the chroma to survive a
    // blend and the row opens on it, so it may as well be a colour rather than a corner.
    // Every tile after it keeps the fade, because a step of the page has nothing to give a
    // blend and would only turn its sleeve grey.
    val gradient = tint

    // The light scheme's accent tile takes paper on request rather than the colour readableOn()
    // would pick — see the same call in CratesGrid, which explains what that costs.
    val leadOnLight = isLead && !SoundvibeColors.IsDark
    val onTint = when {
        leadOnLight -> TintPaper
        // The ink follows whatever is actually behind it, which over a picture is the
        // gradient's own colour and not the flat fill.
        cover != null -> readableOn(gradient)
        else -> readableOn(tint)
    }

    // Both the flat tile and the gradient one end on the same colour where the type sits, so
    // the ink is the same decision either way — which is what keeps a light scheme readable
    // now that the gradient can end on a near-white step of the page.
    val ink = onTint
    val muted = when {
        // Full strength on the light accent tile, where the text has no contrast to spare.
        leadOnLight -> onTint
        else -> onTint.copy(alpha = 0.7f)
    }

    Box(
        modifier = modifier
            .width(TileWidth)
            .aspectRatio(TileAspectRatio)
            .background(tint)
            .clickable(onClick = onClick),
    ) {
        if (cover != null) {
            ArtworkFill(
                model = cover,
                // The fill the tile would have had anyway, so a cover that fails to load
                // leaves a tile rather than a hole — and one that loads late does not flash
                // through some other colour on the way.
                placeholder = { Box(modifier = Modifier.fillMaxSize().background(tint)) },
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        // Tint over frost: the blur is applied to the sleeve and the accent
                        // is laid on the result, which is the order glass works in. The other
                        // way round would blur the flat colour, and a blurred flat colour is
                        // the same flat colour.
                        if (isLead) {
                            Modifier
                                .duotone(accent)
                                .blur(LeadFrost, edgeTreatment = BlurredEdgeTreatment.Rectangle)
                        } else {
                            Modifier
                        },
                    ),
            )
            // Painted up from the bottom edge, so the sleeve keeps its own colours where the
            // fade has not reached it — which is what tells one crate from the next.
            if (!isLead) Box(modifier = Modifier.fillMaxSize().coverGradient(gradient))
        }

        // Inside the fills rather than around them: the padding is for the type, and the
        // picture is full-bleed.
        Box(modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 13.dp)) {
            Text(
                text = "${crate.trackCount} tracks",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = muted,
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
                color = ink,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.BottomStart),
            )
        }
    }
}
