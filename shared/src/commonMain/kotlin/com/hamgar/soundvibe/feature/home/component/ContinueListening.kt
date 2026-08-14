package com.hamgar.soundvibe.feature.home.component

import androidx.compose.foundation.MarqueeSpacing
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hamgar.soundvibe.core.designsystem.component.SectionLabel
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.domain.model.Song

/**
 * Home's headline: the track you were last on, at display size.
 *
 * This replaced the fixed "Put something on the platter" slogan that used to sit in
 * the header that used to sit above it. The page now opens on real content — the largest type on the screen names
 * something you can actually resume, and [NowSpinningDeck] directly below is the way back
 * into it.
 *
 * The title is held to one line. It is set at 38sp against a 24dp page margin, so a long
 * title wrapping to three lines would push the deck off the first screen entirely. Rather
 * than clip a long title, it scrolls: [basicMarquee] only animates when the text actually
 * overflows, so short titles sit still and long ones run start-to-end on a loop.
 */
@Composable
fun ContinueListening(
    song: Song,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        SectionLabel("Continue listening")

        Text(
            text = song.title,
            // 38px / 700 / -.035em / 1.0 — specific to this one block, so it is written here
            // rather than bent into displaySmall, which is the app's generic headline size.
            style = MaterialTheme.typography.displaySmall.copy(
                fontSize = 38.sp,
                lineHeight = 38.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-1.33).sp,
            ),
            color = SoundvibeColors.TextPrimary,
            maxLines = 1,
            // softWrap off so the marquee measures the title at its full intrinsic width
            // instead of letting it break or ellipsize inside the viewport.
            softWrap = false,
            overflow = TextOverflow.Visible,
            modifier = Modifier
                .fillMaxWidth()
                .basicMarquee(
                    iterations = Int.MAX_VALUE,
                    initialDelayMillis = 1_500,
                    repeatDelayMillis = 1_500,
                    // The default gap between the tail and the repeated head is a third of
                    // the container width, which reads as dead air at this type size.
                    spacing = MarqueeSpacing(38.dp),
                    velocity = 40.dp,
                ),
        )

        Text(
            text = "${song.artist} · ${song.album}",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
            color = SoundvibeColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 0.dp),
        )
    }
}
