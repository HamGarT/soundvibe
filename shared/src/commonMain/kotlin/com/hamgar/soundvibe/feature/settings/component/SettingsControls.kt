package com.hamgar.soundvibe.feature.settings.component

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors

/*
 * The design's values, expressed against the theme rather than hard-coded.
 *
 * Every fill in this screen is an alpha over the page — `rgba(255,255,255,.05)` and friends —
 * so they all derive from [SoundvibeColorScheme.overlay], which is white on the dark scheme
 * and near-black on the light one. That is what lets the same alphas read correctly in both.
 */
internal val SettingsText: Color @Composable @ReadOnlyComposable get() = SoundvibeColors.TextPrimary
internal val SettingsMuted: Color @Composable @ReadOnlyComposable get() = SoundvibeColors.TextSecondary
internal val SettingsValue: Color @Composable @ReadOnlyComposable get() = SoundvibeColors.TextSecondary
internal val SettingsCaption: Color @Composable @ReadOnlyComposable get() = SoundvibeColors.TextMuted
internal val SettingsDivider: Color @Composable @ReadOnlyComposable get() = SoundvibeColors.Overlay.copy(alpha = 0.07f)
internal val FlatCardFill: Color @Composable @ReadOnlyComposable get() = SoundvibeColors.Overlay.copy(alpha = 0.05f)
internal val FlatCardBorder: Color @Composable @ReadOnlyComposable get() = SoundvibeColors.Overlay.copy(alpha = 0.07f)
internal val TrackFill: Color @Composable @ReadOnlyComposable get() = SoundvibeColors.Overlay.copy(alpha = 0.06f)
internal val SegmentTrackFill: Color @Composable @ReadOnlyComposable get() = SoundvibeColors.Overlay.copy(alpha = 0.07f)
internal val StepperFill: Color @Composable @ReadOnlyComposable get() = SoundvibeColors.Overlay.copy(alpha = 0.09f)
internal val SwitchOffFill: Color @Composable @ReadOnlyComposable get() = SoundvibeColors.Overlay.copy(alpha = 0.12f)

/**
 * The lifted panel used for the Accent colour and Play time cards.
 *
 * Distinct from [com.hamgar.soundvibe.core.designsystem.component.SoundvibeCard], which is
 * the flat bordered surface the list sections use — this one is a gradient fill with a
 * highlight along its top edge, and the design uses the two to separate "a thing you read"
 * from "a list of rows you operate".
 */
@Composable
internal fun RaisedCard(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(SoundvibeColors.CardRaisedTop, SoundvibeColors.CardRaisedBottom),
                ),
            ),
    ) {
        // `inset 0 1.4px 0 rgba(255,255,255,.08)` — a highlight on the top edge only, which
        // is what makes the panel read as catching light from above.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.4.dp)
                .background(SoundvibeColors.Overlay.copy(alpha = 0.08f)),
        )
        Box(modifier = Modifier.padding(contentPadding)) { content() }
    }
}

/** The flat, hairline-bordered container the PLAYBACK and LIBRARY row lists sit in. */
@Composable
internal fun FlatCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(FlatCardFill)
            .border(1.dp, FlatCardBorder, shape)
            .padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
        content()
    }
}

/**
 * One row of a [FlatCard]: a title, an optional supporting line, and a trailing control.
 *
 * [showDivider] draws the hairline *below* the row, so the last row in a card passes false
 * and the card ends on its own border rather than a stray line.
 */
@Composable
internal fun SettingsRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    showDivider: Boolean = true,
    onClick: (() -> Unit)? = null,
    trailing: @Composable () -> Unit,
) {
    Column(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .padding(vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Weighted so a long subtitle wraps instead of squeezing the control.
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = SettingsText,
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = SettingsMuted,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
            trailing()
        }
        if (showDivider) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(SettingsDivider))
        }
    }
}

/**
 * A pill of mutually exclusive options, used for the theme, glow and sleep-timer pickers.
 *
 * [fill] switches between the design's two sizes rather than exposing every measurement as a
 * parameter: true spreads the options evenly across the full width in the display face (the
 * theme picker), false sizes each one to its label in the mono caption face (the two inline
 * pickers). The measurements only ever move together, so one flag beats six arguments.
 *
 * [labelStyle] overrides the style for a single option. It exists for the typeface picker,
 * where each option is set in the face it selects — a font is chosen by looking at it, and
 * three identically-set words would say nothing about the choice. Null everywhere else.
 */
@Composable
internal fun <T> SegmentedControl(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    fill: Boolean = false,
    accent: Color = SoundvibeColors.Accent,
    labelStyle: ((T) -> TextStyle)? = null,
) {
    val optionPadding = if (fill) {
        PaddingValues(vertical = 10.dp)
    } else {
        PaddingValues(horizontal = 11.dp, vertical = 6.dp)
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(if (fill) 14.dp else 11.dp))
            .background(if (fill) TrackFill else SegmentTrackFill)
            .padding(if (fill) 4.dp else 3.dp),
        horizontalArrangement = Arrangement.spacedBy(if (fill) 4.dp else 3.dp),
    ) {
        options.forEach { option ->
            val isSelected = option == selected
            // Animated so the selection shifts in tone rather than snapping between fills.
            val background by animateColorAsState(
                targetValue = if (isSelected) accent.copy(alpha = 0.18f) else Color.Transparent,
                animationSpec = tween(180),
                label = "segment-bg",
            )
            val content by animateColorAsState(
                targetValue = if (isSelected) accent else SettingsMuted,
                animationSpec = tween(180),
                label = "segment-fg",
            )
            SegmentOption(
                fill = fill,
                background = background,
                onClick = { onSelect(option) },
            ) {
                Text(
                    text = label(option),
                    style = labelStyle?.invoke(option) ?: if (fill) {
                        MaterialTheme.typography.titleSmall.copy(fontSize = 13.sp)
                    } else {
                        MaterialTheme.typography.labelSmall
                    },
                    color = content,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(optionPadding),
                )
            }
        }
    }
}

@Composable
private fun RowScope.SegmentOption(
    fill: Boolean,
    background: Color,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .then(if (fill) Modifier.weight(1f) else Modifier)
            .clip(RoundedCornerShape(if (fill) 11.dp else 9.dp))
            .background(background)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
        content = { content() },
    )
}

/**
 * The on/off switch. Hand-drawn rather than Material's `Switch`, whose thumb carries an
 * elevation shadow and a ripple-sized touch halo that the design's flat 44×26 pill does not
 * have — overriding those is more work than drawing two rounded boxes.
 */
@Composable
internal fun SettingsSwitch(
    checked: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = SoundvibeColors.Accent,
) {
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 21.dp else 3.dp,
        animationSpec = tween(180),
        label = "switch-thumb",
    )
    val track by animateColorAsState(
        targetValue = if (checked) accent else SwitchOffFill,
        animationSpec = tween(180),
        label = "switch-track",
    )
    Box(
        modifier = modifier
            .size(width = 44.dp, height = 26.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(track)
            .clickable(onClick = onToggle),
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset, y = 3.dp)
                .size(20.dp)
                .clip(CircleShape)
                .background(SettingsText),
        )
    }
}

/**
 * A −/value/+ stepper. The buttons are always tappable; clamping is the caller's job, so
 * the control has no opinion about the range it is stepping through.
 */
@Composable
internal fun Stepper(
    value: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = SoundvibeColors.Accent,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        StepperButton(isIncrement = false, onClick = onDecrement)
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp, letterSpacing = 0.sp),
            color = accent,
            textAlign = TextAlign.Center,
            modifier = Modifier.size(width = 30.dp, height = 16.dp),
        )
        StepperButton(isIncrement = true, onClick = onIncrement)
    }
}

@Composable
private fun StepperButton(isIncrement: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(StepperFill)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        // A minus is the horizontal bar alone; a plus adds the vertical one over it.
        Box(Modifier.size(width = 10.dp, height = 2.dp).clip(RoundedCornerShape(2.dp)).background(SettingsText))
        if (isIncrement) {
            Box(Modifier.size(width = 2.dp, height = 10.dp).clip(RoundedCornerShape(2.dp)).background(SettingsText))
        }
    }
}

/**
 * The accent picker: circular swatches, the selected one ringed.
 *
 * The ring is drawn as a border on a box *larger* than the swatch rather than on the swatch
 * itself, reproducing CSS `outline-offset` — a border would eat into the colour and make the
 * selected dot read as smaller than its neighbours.
 */
@Composable
internal fun SwatchRow(
    colors: List<Color>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        colors.forEachIndexed { index, color ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .aspectRatio(1f)
                    .clickable { onSelect(index) },
                contentAlignment = Alignment.Center,
            ) {
                if (index == selectedIndex) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .border(2.dp, color, CircleShape),
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(5.dp)
                        .clip(CircleShape)
                        .background(color),
                )
            }
        }
    }
}
