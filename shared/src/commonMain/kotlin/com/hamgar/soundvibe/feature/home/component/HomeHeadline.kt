package com.hamgar.soundvibe.feature.home.component

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors

/**
 * Home's fixed headline.
 *
 * A slogan rather than the current track's title, which is what used to sit here. Naming the
 * track at display size meant the largest type on the page changed every time playback did,
 * and the same words were then repeated in the card directly below it. An invitation is the
 * one thing on this page that is true whether or not anything is playing, so it is the one
 * thing that can hold the top of it.
 *
 * The line break is written into the string rather than left to the layout. Two lines is what
 * gives the page a masthead rather than a caption, and where the break falls is part of that —
 * left to wrap, a wide screen would set the whole slogan on one line and a narrow one would
 * break it after "on".
 */
@Composable
fun HomeHeadline(modifier: Modifier = Modifier) {
    Text(
        text = "Put something\non the platter",
        // Specific to this one block, like the headline it replaces: displaySmall is the
        // app's generic headline size and is used at its own scale elsewhere.
        style = MaterialTheme.typography.displaySmall.copy(
            fontSize = 34.sp,
            lineHeight = 38.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-1.2).sp,
        ),
        color = SoundvibeColors.TextPrimary,
        modifier = modifier.fillMaxWidth(),
    )
}
