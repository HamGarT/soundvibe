package com.hamgar.soundvibe.core.designsystem.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors

/**
 * The wide-tracked uppercase label used for every section marker and inline caption
 * ("LISTENING NOW", "NOW SPINNING", "18 TRACKS"). Uppercasing happens here so call sites
 * pass natural text and no screen has to remember the convention.
 */
@Composable
fun SectionLabel(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = SoundvibeColors.TextMuted,
    style: TextStyle? = null,
) {
    Text(
        text = text.uppercase(),
        style = style ?: MaterialTheme.typography.labelMedium.copy(letterSpacing = -(0.sp)),
        color = color,
        modifier = modifier,
    )
}

/**
 * A section marker with an optional accent action on the right ("CRATES … ALL PLAYLISTS").
 * The action is a plain clickable label rather than a `TextButton` — Material's button
 * padding would break the alignment with the label on the left.
 */
@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    titleStyle: TextStyle? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SectionLabel(title, style = titleStyle)
        if (actionLabel != null && onActionClick != null) {
            SectionLabel(
                text = actionLabel,
                color = SoundvibeColors.Accent,
                modifier = Modifier.clickable(onClick = onActionClick),
            )
        }
    }
}
