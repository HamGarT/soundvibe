package com.hamgar.soundvibe.feature.playlists.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hamgar.soundvibe.core.designsystem.component.SearchGlyph
import com.hamgar.soundvibe.core.designsystem.component.TuneGlyph
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.feature.playlists.CratesTab

/** Matches the segmented control in Settings and the period toggle on Top songs. */
private const val SelectionMillis = 180

/**
 * The two shelf names, set as the screen's own masthead.
 *
 * Deliberately *not* a pill toggle sitting under a "Crates" title. The screen below is a flat,
 * full-bleed sheet of hairline-ruled tiles with square corners; a rounded, inset capsule is the
 * one shape on the page that would look bolted on, and pairing it with a title would print the
 * word "Crates" twice. Making the labels themselves the header costs nothing — the header had no
 * back arrow and no action to hold — and turns the switch into the thing you were already
 * reading.
 *
 * Selection is carried by weight and ink, with a short accent rule under the live tab: the same
 * "text colour only" language as the Now Playing tabs, plus one mark, because here the two panes
 * look nothing alike and the eye should not have to compare greys to know which is on.
 *
 * The rule is a fixed [UnderlineWidth] under the start of the label rather than a full underline,
 * so switching between labels of different lengths does not change how much accent is on screen.
 */
private val UnderlineWidth = 26.dp

/**
 * Roughly the cap height of the 30sp labels, which is what makes "bottom edge on the baseline"
 * come out optically centred on the words rather than merely aligned to them.
 */
private val GlyphSize = 21.dp

@Composable
internal fun CratesTabs(
    selected: CratesTab,
    onSelected: (CratesTab) -> Unit,
    isSearchOpen: Boolean,
    onToggleSearch: () -> Unit,
    isOptionsOpen: Boolean,
    onOpenOptions: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 22.dp, end = 22.dp, top = 10.dp, bottom = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        // The labels are grouped and weighted, and that weight is what keeps the glyphs from
        // being crushed. A Row measures its unweighted children in order, each against what
        // the previous ones left — so with everything flat, 30sp labels at a large font scale
        // took the whole width and the two glyphs were measured last against nothing left.
        // They collapsed into each other, which is what "the icon sticks to the search glyph"
        // was. Weighted children are measured *after* the unweighted ones, so this way the
        // glyphs take their 21dp first and the labels get what remains.
        //
        // The group also replaces the spacer that used to push the glyphs right: it fills the
        // space either way, and one child cannot both hold the labels and be a gap.
        Row(
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.Bottom,
            // Its own baseline is its first label's, which is what the glyphs align against.
            modifier = Modifier.weight(1f).alignByBaseline(),
        ) {
            CratesTab.entries.forEach { tab ->
                TabLabel(
                    tab = tab,
                    isSelected = tab == selected,
                    onClick = { onSelected(tab) },
                    // The Column's own baseline is its first child's, so this is the label
                    // text's baseline — which is what the glyph beside it is lined up against.
                    modifier = Modifier.alignByBaseline(),
                )
            }
        }

        // The same affordance the Songs header carries, in the same corner: a glyph that opens
        // a field rather than a field standing on a page nobody is searching. Tinted while
        // open, so the header still says why the shelf is short once the field has scrolled
        // out of mind.
        //
        // Sat on the words' baseline rather than padded off the bottom of the row. The row's
        // bottom is the accent rule under the selected tab, and a fixed padding up from it was
        // a guess at where the type happened to sit — which drifts the moment the user changes
        // their font scale. Aligning the glyph's *bottom* edge to the baseline centres it on
        // the capitals, since it is drawn at roughly their height.
        // Sliders rather than the layout toggle this used to be. That one had to double as
        // its own label — the icon *was* the setting — which worked while there was one
        // setting and stopped working the moment the grid had styles too. This says "there
        // are choices here" and lets the sheet name them.
        //
        // Tinted while its sheet is open, like the search glyph beside it: the same rule, that
        // the masthead keeps saying what is on.
        TuneGlyph(
            size = GlyphSize,
            color = if (isOptionsOpen) SoundvibeColors.Accent else SoundvibeColors.TextSecondary,
            modifier = Modifier
                .alignBy { it.measuredHeight }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onOpenOptions,
                ),
        )

        SearchGlyph(
            size = GlyphSize,
            color = if (isSearchOpen) SoundvibeColors.Accent else SoundvibeColors.TextSecondary,
            modifier = Modifier
                .alignBy { it.measuredHeight }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onToggleSearch,
                ),
        )
    }
}

@Composable
private fun TabLabel(
    tab: CratesTab,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ink by animateColorAsState(
        targetValue = if (isSelected) SoundvibeColors.TextPrimary else SoundvibeColors.TextMuted,
        animationSpec = tween(SelectionMillis),
        label = "crates-tab-ink",
    )
    val rule by animateColorAsState(
        targetValue = if (isSelected) SoundvibeColors.Accent else Color.Transparent,
        animationSpec = tween(SelectionMillis),
        label = "crates-tab-rule",
    )

    Column(
        modifier = modifier.clickable(
            // No ripple: a rounded highlight around a bare word would reintroduce exactly the
            // capsule this header exists to avoid.
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onClick,
        ),
    ) {
        Text(
            text = tab.label,
            style = MaterialTheme.typography.displaySmall.copy(
                fontSize = 20.sp,
                lineHeight = 32.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-1).sp,
            ),
            color = ink,
            // At a font scale large enough that both words no longer fit beside the glyphs,
            // the second one shortens rather than being measured to nothing. A clipped word
            // is still a word you can read the start of and a target you can hit; a word of
            // zero width is a tab that has vanished.
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Box(
            modifier = Modifier
                .padding(top = 6.dp)
                .width(UnderlineWidth)
                .height(3.dp)
                .background(rule),
        )
    }
}
