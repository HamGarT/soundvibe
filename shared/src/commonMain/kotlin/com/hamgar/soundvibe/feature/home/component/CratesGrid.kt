package com.hamgar.soundvibe.feature.home.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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

private const val Columns = 2

/** Slightly taller than square — `aspect-ratio: 1 / 1.05`. */
private const val TileAspectRatio = 1f / 1.05f

/** The rule between tiles, matching the summary rows above. */
private const val GridRuleAlpha = 0.09f
private val GridRule = 1.dp

/**
 * Playlists ("crates") as a full-bleed two-column grid.
 *
 * The top-left tile is always the flat accent; every other tile is a step of the page
 * background, picked by hashing the playlist id. So the grid always opens on the user's colour
 * and settles into the page from there, rather than scattering colour through it.
 *
 * Was a horizontally scrolling row of 150dp covers, which hid every crate past the second one
 * behind a gesture and gave each of them a caption underneath instead of on the artwork. The
 * grid shows four at once at nearly twice the size, and the tile *is* the cover — name and
 * count sit on the tint rather than below it.
 *
 * Laid out by hand rather than with `LazyVerticalGrid` because this sits inside Home's
 * `LazyColumn`, and nesting a lazy list in a lazy list of the same axis is an error. The counts
 * here are small (a user's playlists, not their library), so the cost of composing them all is
 * nothing.
 *
 * The 1dp gaps are the parent's background showing through, exactly as CSS `gap` works — which
 * also means a trailing odd tile leaves its neighbouring cell showing that same faint wash,
 * rather than a hole.
 */
@Composable
fun CratesGrid(
    crates: List<Playlist>,
    onCrateClick: (Playlist) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(SoundvibeColors.Overlay.copy(alpha = GridRuleAlpha)),
        verticalArrangement = Arrangement.spacedBy(GridRule),
    ) {
        crates.chunked(Columns).forEachIndexed { rowIndex, rowCrates ->
            Row(horizontalArrangement = Arrangement.spacedBy(GridRule)) {
                rowCrates.forEachIndexed { columnIndex, crate ->
                    CrateTile(
                        crate = crate,
                        isLead = rowIndex == 0 && columnIndex == 0,
                        onClick = { onCrateClick(crate) },
                        modifier = Modifier.weight(1f),
                    )
                }
                repeat(Columns - rowCrates.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

/**
 * @param isLead the top-left tile, which is always the flat accent. It is a fixed position
 *   rather than a hashed one so the grid opens on the accent every time — the colour is the
 *   user's choice, and burying it on whichever tile happened to hash to it would waste it.
 *   Every other tile takes a step of the page background, keyed on the playlist id.
 */
@Composable
private fun CrateTile(
    crate: Playlist,
    isLead: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tint = if (isLead) SoundvibeColors.Accent else placeholderArtworkColor(crate.id)

    /**
     * The light scheme's accent tile takes paper on request, rather than the colour
     * [readableOn] would choose.
     *
     * Worth knowing what it costs: the light accent is solved to clear 3.5:1 against a *white
     * page*, which makes it a mid-tone, and paper over a mid-tone is thin. The name holds up —
     * at 26sp bold it is large text, needing 3:1, and it measures 3.0–3.2:1 for four of the six
     * accents. Rose is the outlier at 2.4:1. The count is small text and does not clear 4.5:1
     * on any accent.
     *
     * The fix, if it ever matters, is not to swap the text back but to deepen this one tile's
     * fill — the light accent is solved for a constraint (legibility *on* white) that a filled
     * tile does not have.
     */
    val leadOnLight = isLead && !SoundvibeColors.IsDark

    // Every other tile picks its own text. A tile can be anything from near-black to
    // near-white, and both text colours come from the one decision, so the count can never end
    // up light on a light tile while the name is dark.
    val onTint = if (leadOnLight) TintPaper else readableOn(tint)

    Box(
        modifier = modifier
            .aspectRatio(TileAspectRatio)
            .background(tint)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Text(
            text = "${crate.trackCount} tracks",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
            // Full strength on the light accent tile. The 70% step is a softening that assumes
            // the text has contrast to spare, and there it has none — it would take an already
            // thin 3.2:1 down to 2.3:1 for no visual gain.
            color = if (leadOnLight) onTint else onTint.copy(alpha = 0.7f),
            modifier = Modifier.align(Alignment.TopStart),
        )
        Text(
            text = crate.name,
            // 26px / 700 / -.03em / 1.0 — the tile's whole point is that the name is big
            // enough to read as cover lettering rather than as a caption.
            style = MaterialTheme.typography.displaySmall.copy(
                fontSize = 26.sp,
                lineHeight = 26.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.78).sp,
            ),
            color = onTint,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.BottomStart),
        )
    }
}
