package com.hamgar.soundvibe.feature.home.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hamgar.soundvibe.core.designsystem.component.ArrowUpRightGlyph
import com.hamgar.soundvibe.core.designsystem.component.ArtworkFill
import com.hamgar.soundvibe.core.designsystem.component.SectionLabel
import com.hamgar.soundvibe.core.designsystem.component.VinylRecord
import com.hamgar.soundvibe.core.designsystem.component.diagonalStripes
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors

private val DeckHeight = 150.dp
private val PlatterSize = 104.dp
private val SpindleSize = 44.dp
private val SleeveBandWidth = 14.dp

/**
 * The two panel widths, as fractions of the strip. They sum to 1.
 *
 * Two, not three: the accent stripes and the cover. An earlier cut had a third sleeve past the
 * cover, which just repeated the striped idea a second time and left the strip reading as a
 * pattern rather than as one record next to its artwork.
 */
private const val LeadSleeveFraction = 0.44f
private const val ArtSleeveFraction = 1f - LeadSleeveFraction

/**
 * Where the platter's centre sits, as a fraction of the width — exactly on the seam between
 * the two panels. The record straddling that join is what makes the strip read as a sleeve
 * with its record pulled half out, rather than as two coloured blocks side by side.
 */
private const val PlatterCenterFraction = LeadSleeveFraction

// Fixed rather than themed, like the stripes in StripedArtwork: this is stand-in cover art,
// not a surface, so it should not shift when the accent or the light/dark scheme does. The
// lead sleeve is the exception — it carries the accent, which is the point of it.
private val ArtPlaceholderBase = Color(0xFF1A1A20)
private val ArtPlaceholderStripe = Color(0xFF3A3A42)

private val SpindleWhite = Color(0xFFF2F2F4)
private val SpindleInk = Color(0xFF0D0D11)

/**
 * The deck: a full-bleed strip of two panels — the accent-striped sleeve and the current
 * track's cover — with the platter sitting across the seam between them and the spindle acting
 * as the door into Now Playing.
 *
 * Full-bleed deliberately — it runs edge to edge while everything above and below holds the
 * 24dp page margin, which is what makes it read as hardware the page is laid over rather than
 * as one more card in a stack. It replaced a rounded, inset "now spinning" card that read as
 * exactly that.
 *
 * The whole strip is the tap target, not just the spindle. A 104dp record with a 44dp button
 * in the middle invites aiming at the small circle; making the strip clickable means the
 * obvious gesture — tap the big spinning thing — works.
 */
@Composable
fun NowSpinningDeck(
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    albumArtUri: String? = null,
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(DeckHeight)
            .clickable(onClick = onClick),
    ) {
        // Resolved from the measured width rather than expressed as a fractional offset,
        // because the platter has to be centred on the seam in *dp* and the seam is only
        // known once the strip has a width.
        val platterCenterX: Dp = maxWidth * PlatterCenterFraction

        Row(modifier = Modifier.fillMaxSize()) {
            Sleeve(
                widthFraction = LeadSleeveFraction,
                base = SoundvibeColors.Surface,
                stripe = SoundvibeColors.Accent,
                labelAlpha = 0.92f,
            )
            ArtSleeve(albumArtUri = albumArtUri)
        }

        VinylRecord(
            size = PlatterSize,
            isSpinning = isPlaying,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset(x = platterCenterX - PlatterSize / 2),
        )

        // Sits exactly over the record's own paper label, so the two read as one object.
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset(x = platterCenterX - SpindleSize / 2)
                .size(SpindleSize)
                .background(SpindleWhite, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            ArrowUpRightGlyph(size = 19.dp, color = SpindleInk)
        }
    }
}

/**
 * One striped sleeve. [labelAlpha] is what separates the lead sleeve from the one behind it —
 * the caption is the same size and position on both, and only its weight says which is nearer.
 */
@Composable
private fun RowScope.Sleeve(
    widthFraction: Float,
    base: Color,
    stripe: Color,
    labelAlpha: Float,
) {
    Box(
        modifier = Modifier
            .weight(widthFraction)
            .fillMaxHeight()
            .diagonalStripes(base, stripe, SleeveBandWidth),
    ) {
        SectionLabel(
            text = "",
            color = Color.White.copy(alpha = labelAlpha),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 12.dp, bottom = 10.dp),
        )
    }
}

/**
 * The trailing panel — the current track's actual cover, falling back to grey stripes when
 * there is none, when it is still loading, or when it failed to load.
 *
 * The "COVER ART" caption goes with the stripes rather than staying pinned to the panel: it is
 * the label *for* the placeholder, so leaving it burned across a real cover would read as a
 * watermark on the artwork.
 *
 * Only this panel takes the art. The lead sleeve stays striped in the accent — it is the
 * record that is on the platter, and the platter is already sitting across it.
 */
@Composable
private fun RowScope.ArtSleeve(albumArtUri: String?) {
    ArtworkFill(
        model = albumArtUri,
        modifier = Modifier
            .weight(ArtSleeveFraction)
            .fillMaxHeight(),
        contentDescription = null,
        placeholder = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .diagonalStripes(ArtPlaceholderBase, ArtPlaceholderStripe, SleeveBandWidth),
            ) {
                SectionLabel(
                    text = "Cover art",
                    color = Color.White.copy(alpha = 0.55f),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 12.dp, bottom = 10.dp),
                )
            }
        },
    )
}
