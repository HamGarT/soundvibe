package com.hamgar.soundvibe.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors

/**
 * One pill in a horizontal filter row — the selected one wears the accent, the rest sit on
 * the page's own surface. Lives here rather than inside any one screen so every chip row in
 * the app (format filters on Songs, result kinds on Online search) reads and taps the same.
 *
 * Every colour here is opaque on purpose. The page can be a photograph, and a chip washed
 * over it let the picture through — the row read as smudges on the image rather than as
 * controls sitting on it. So the fills are the scheme's solid tokens: [SoundvibeColors.Surface]
 * for the resting pill and [SoundvibeColors.AccentContainer] for the chosen one, the same
 * opaque container the mini player bar is built from. The outlines are solid too —
 * [SoundvibeColors.Hairline], the card border, rather than a wash of white or black whose
 * apparent strength flips with the theme.
 */
@Composable
fun FilterPill(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    labelStyle: TextStyle = MaterialTheme.typography.labelMedium,
) {
    val shape = RoundedCornerShape(20.dp)
    Text(
        text = label,
        style = labelStyle,
        color = if (isSelected)  Color.White else SoundvibeColors.TextSecondary,
        modifier = modifier
            .background(
                color = if (isSelected) {
                    SoundvibeColors.Accent
                } else {
                    SoundvibeColors.Surface
                },
                shape = shape,
            )
            .border(
                width = 1.dp,
                color = if (isSelected) SoundvibeColors.Accent else SoundvibeColors.Hairline,
                shape = shape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
    )
}
