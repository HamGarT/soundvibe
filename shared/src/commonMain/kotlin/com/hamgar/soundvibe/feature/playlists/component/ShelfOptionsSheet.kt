package com.hamgar.soundvibe.feature.playlists.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hamgar.soundvibe.core.designsystem.component.ScrimBackdrop
import com.hamgar.soundvibe.core.designsystem.component.CheckGlyph
import com.hamgar.soundvibe.core.designsystem.component.GridViewGlyph
import com.hamgar.soundvibe.core.designsystem.component.ListViewGlyph
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.domain.model.ShelfGridStyle
import com.hamgar.soundvibe.domain.model.ShelfViewMode
import com.hamgar.soundvibe.feature.queue.SheetTransitionMillis

private val SheetCorner = 22.dp

/**
 * How the shelf on screen is displayed — the sheet behind the masthead's sliders.
 *
 * A sheet rather than the toggle it replaces because there is now more than one question to
 * ask, and a single glyph can only answer one. It also gives every option a name: an icon that
 * silently swapped the layout said nothing about what it would do, and nothing at all about
 * the grid having styles.
 *
 * Everything here applies to the shelf underneath it and not to the other tab — see
 * `PlaylistsViewModel.onViewModeSelected`.
 *
 * The grid style only appears while the shelf *is* a grid. Offering it under a list would be
 * offering a setting with nothing to change, and greying it out would put a dead row on a
 * sheet with three live ones.
 */
@Composable
internal fun ShelfOptionsSheet(
    visible: Boolean,
    viewMode: ShelfViewMode,
    gridStyle: ShelfGridStyle,
    onViewModeSelected: (ShelfViewMode) -> Unit,
    onGridStyleSelected: (ShelfGridStyle) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(SheetTransitionMillis)),
            exit = fadeOut(tween(SheetTransitionMillis)),
            modifier = Modifier.matchParentSize(),
        ) {
            ScrimBackdrop(onDismiss = onDismiss, alpha = 0.55f)
        }

        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically(tween(SheetTransitionMillis, easing = FastOutSlowInEasing)) { it },
            exit = slideOutVertically(tween(SheetTransitionMillis, easing = FastOutSlowInEasing)) { it },
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = SheetCorner, topEnd = SheetCorner))
                    .background(SoundvibeColors.Surface)
                    // After the fill, so the surface reaches the physical edge and only the
                    // content is held clear of the navigation bar.
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                    .padding(start = 22.dp, end = 22.dp, top = 14.dp, bottom = 22.dp),
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(bottom = 18.dp)
                        .size(width = 44.dp, height = 4.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(SoundvibeColors.Overlay.copy(alpha = 0.18f)),
                )

                SectionLabel(text = "Layout")
                OptionRow(
                    icon = { ink -> GridViewGlyph(size = 19.dp, color = ink) },
                    label = "Grid",
                    selected = viewMode == ShelfViewMode.GRID,
                    onClick = { onViewModeSelected(ShelfViewMode.GRID) },
                )
                OptionRow(
                    icon = { ink -> ListViewGlyph(size = 19.dp, color = ink) },
                    label = "List",
                    selected = viewMode == ShelfViewMode.LIST,
                    onClick = { onViewModeSelected(ShelfViewMode.LIST) },
                )

                if (viewMode == ShelfViewMode.GRID) {
                    SectionLabel(text = "Grid style", modifier = Modifier.padding(top = 14.dp))
                    OptionRow(
                        icon = { ink -> StyleSwatch(style = ShelfGridStyle.FLUSH, color = ink) },
                        label = "Edge to edge",
                        selected = gridStyle == ShelfGridStyle.FLUSH,
                        onClick = { onGridStyleSelected(ShelfGridStyle.FLUSH) },
                    )
                    OptionRow(
                        icon = { ink -> StyleSwatch(style = ShelfGridStyle.SPACED, color = ink) },
                        label = "Spaced",
                        selected = gridStyle == ShelfGridStyle.SPACED,
                        onClick = { onGridStyleSelected(ShelfGridStyle.SPACED) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = SoundvibeColors.TextMuted,
        modifier = modifier.padding(bottom = 4.dp),
    )
}

/**
 * One choice.
 *
 * The tick sits on the right and the icon on the left, so the column of ticks reads as "which
 * one is on" without the eye having to re-read the labels. The icon takes the row's ink as a
 * parameter rather than picking it, so the whole row lights up together.
 */
@Composable
private fun OptionRow(
    icon: @Composable (Color) -> Unit,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val ink = if (selected) SoundvibeColors.Accent else SoundvibeColors.TextPrimary

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 13.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        icon(if (selected) SoundvibeColors.Accent else SoundvibeColors.TextSecondary)

        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
            color = ink,
            modifier = Modifier.weight(1f),
        )

        if (selected) {
            CheckGlyph(size = 15.dp, color = SoundvibeColors.Accent)
        }
    }
}

/**
 * Four cells drawn the way the style would draw them — flush and square, or apart and rounded.
 *
 * A miniature of the thing being chosen rather than an abstract icon: "edge to edge" and
 * "spaced" are words about a shape, and the shape is the shortest way to say them.
 */
@Composable
private fun StyleSwatch(style: ShelfGridStyle, color: Color) {
    val gap = if (style == ShelfGridStyle.FLUSH) 0.dp else 2.5.dp
    val corner = if (style == ShelfGridStyle.FLUSH) 0.dp else 2.5.dp

    Column(
        modifier = Modifier.size(19.dp),
        verticalArrangement = Arrangement.spacedBy(gap),
    ) {
        repeat(2) {
            Row(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(gap),
            ) {
                repeat(2) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .clip(RoundedCornerShape(corner))
                            .background(color),
                    )
                }
            }
        }
    }
}
