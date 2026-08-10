package com.hamgar.soundvibe.feature.home.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hamgar.soundvibe.core.designsystem.component.ArrowUpRightGlyph
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors

/** The rule between and around the summary rows — `rgba(255,255,255,.09)` in the design. */
private const val RuleAlpha = 0.09f

/**
 * The full-bleed "door into another screen" row Home uses for friends and for top songs.
 *
 * Shared because the two are the same object: a glyph, two lines of text, an arrow, hairlines
 * above and below, and the page margin applied *inside* the row so the rules reach the screen
 * edges. Writing each one separately is how the two drifted apart last time.
 *
 * [showTopRule] exists because consecutive rows would otherwise double their shared rule into
 * a 2dp line — the first row in a run draws its own top rule and the rest inherit the one
 * above them.
 */
@Composable
fun HomeSummaryRow(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showTopRule: Boolean = false,
    leading: @Composable () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        if (showTopRule) HorizontalRule()

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 24.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            leading()
            Column(modifier = Modifier.weight(1f), content = content)
            ArrowUpRightGlyph(size = 18.dp, color = SoundvibeColors.TextSecondary)
        }

        HorizontalRule()
    }
}

@Composable
private fun HorizontalRule() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(SoundvibeColors.Overlay.copy(alpha = RuleAlpha)),
    )
}
