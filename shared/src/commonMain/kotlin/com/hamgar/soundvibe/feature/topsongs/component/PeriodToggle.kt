package com.hamgar.soundvibe.feature.topsongs.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.core.designsystem.theme.TintInk
import com.hamgar.soundvibe.core.designsystem.theme.TintPaper
import com.hamgar.soundvibe.core.designsystem.theme.contrastRatio
import com.hamgar.soundvibe.core.designsystem.theme.readableOn
import com.hamgar.soundvibe.domain.model.StatsPeriod

/** Matches the segmented control in Settings, so the two read as the same widget. */
private const val SelectionMillis = 180

/**
 * The floor the theme-inverted label has to clear before it is overruled.
 *
 * 3:1 is WCAG's bar for large and non-text content, which is what this is — a short bold
 * label on a chip, not body copy.
 */
private const val PillTextMinContrast = 3f

/**
 * Ink on the dark scheme, paper on the light one — unless that would be illegible.
 *
 * Not [readableOn], which simply maximises contrast: against the light scheme's accent, ink
 * scores about 5.3:1 and paper about 3.1:1, so it picks ink and the selected pill keeps dark
 * type on both themes. Both are readable; the theme-inverted one is the one that looks like a
 * selected chip, so the choice here is aesthetic and the contrast check only vetoes it.
 *
 * The veto is what a plain `if (isDark)` would miss. A custom accent is used literally on the
 * dark scheme (see `customAccentSpec`), so a hex like `#2A1B4D` yields a near-black pill where
 * ink would score 1.2:1 — below the floor, and paper is used instead.
 */
private fun pillTextColor(pill: Color, isDark: Boolean): Color {
    val preferred = if (isDark) TintInk else TintPaper
    return if (contrastRatio(pill, preferred) >= PillTextMinContrast) preferred else readableOn(pill)
}

/** Daily / Weekly / Monthly, as one inset segmented control. */
@Composable
fun PeriodToggle(
    selected: StatsPeriod,
    onSelected: (StatsPeriod) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(SoundvibeColors.Overlay.copy(alpha = 0.06f), RoundedCornerShape(14.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        val accent = SoundvibeColors.Accent

        StatsPeriod.entries.forEach { period ->
            val isSelected = period == selected
            // A solid accent pill, animated so the selection shifts in tone rather than
            // snapping.
            val background by animateColorAsState(
                targetValue = if (isSelected) accent else Color.Transparent,
                animationSpec = tween(SelectionMillis),
                label = "period-bg",
            )
            val content by animateColorAsState(
                targetValue = if (isSelected) {
                    pillTextColor(accent, isDark = SoundvibeColors.IsDark)
                } else {
                    SoundvibeColors.TextSecondary
                },
                animationSpec = tween(SelectionMillis),
                label = "period-fg",
            )
            Text(
                text = period.name.lowercase().replaceFirstChar(Char::uppercase),
                style = MaterialTheme.typography.titleSmall,
                color = content,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .weight(1f)
                    .background(color = background, shape = RoundedCornerShape(11.dp))
                    .clickable { onSelected(period) }
                    .padding(vertical = 9.dp),
            )
        }
    }
}
