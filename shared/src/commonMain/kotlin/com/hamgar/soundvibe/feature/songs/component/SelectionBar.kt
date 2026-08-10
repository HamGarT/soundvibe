package com.hamgar.soundvibe.feature.songs.component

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hamgar.soundvibe.core.common.formatStorageSize
import com.hamgar.soundvibe.core.designsystem.component.CloseGlyph
import com.hamgar.soundvibe.core.designsystem.component.TrashGlyph
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors

/**
 * Replaces the count/sort line while tracks are selected: what is selected, and select-all.
 *
 * In place of the summary row rather than above it, so turning selection on does not push the
 * list down — the same reason the row's tick covers its artwork instead of sitting beside it.
 * It also keeps the two mutually exclusive on screen, which is what they are: sorting a list
 * you are part-way through selecting is not a thing anyone wants to do mid-gesture.
 *
 * **Deliberately carries no delete button.** This bar scrolls with the list, so on a long
 * library a selection made near the bottom would leave the delete a full scroll away. The
 * action lives in the fixed header instead; this is status and select-all only.
 */
@Composable
fun SelectionBar(
    selectedCount: Int,
    selectedSizeBytes: Long,
    allSelected: Boolean,
    onClearSelection: () -> Unit,
    onSelectAllToggled: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CloseGlyph(
            size = 18.dp,
            color = SoundvibeColors.TextSecondary,
            modifier = Modifier.clickable(onClick = onClearSelection),
        )

        // One line, clipped rather than wrapped: this is the only flexible child, so on a
        // narrow screen with a big selection it is what has to give — and a bar that grows to
        // two lines would shove the list down every time the count crossed a digit.
        Text(
            text = "$selectedCount SELECTED · ${formatStorageSize(selectedSizeBytes).uppercase()}",
            style = MaterialTheme.typography.labelSmall,
            color = SoundvibeColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )

        Text(
            text = if (allSelected) "NONE" else "ALL",
            style = MaterialTheme.typography.labelSmall,
            color = SoundvibeColors.Accent,
            modifier = Modifier.clickable(onClick = onSelectAllToggled),
        )

    }
}

/** The same red `TrashGlyph` already defaults to — destructive actions share one colour. */
internal val DeleteRed = Color(0xFFD9556A)

/** Ink on the filled delete button. Near-black rather than white: the red is a mid-tone, and
 *  white on it measures about 3:1 where this measures about 8:1. */
internal val OnDeleteRed = Color(0xFF16090C)
