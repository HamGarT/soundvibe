package com.hamgar.soundvibe.feature.home.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hamgar.soundvibe.core.designsystem.component.diagonalStripes
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.domain.model.Friend

private val AvatarSize = 34.dp
private val AvatarBandWidth = 5.dp

/** How far the second avatar tucks under the first. */
private val AvatarOverlap = 13.dp

// The trailing avatar's stripes. The leading one takes the accent; this one is the same cream
// pair the deck's outermost sleeve uses, so the stack reads as two different records.
private val SecondAvatarBase = Color(0xFF3A3A42)
private val SecondAvatarStripe = Color(0xFFEFECE5)

/**
 * Friends, collapsed from a scrolling strip of avatars into a single summary row.
 *
 * The strip listed everyone with a name under each face and told you nothing about what any of
 * them were doing. This names one — whoever is at the head of the list — and what they are
 * playing, which is the thing that actually makes you tap through. The stacked avatars are now
 * decoration for the count, not individual targets, so the whole row opens the Friends screen.
 *
 * Only shown when someone is online; see the call site in `HomeScreen`.
 */
@Composable
fun ListeningNowRow(
    friends: List<Friend>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showTopRule: Boolean = false,
) {
    val lead = friends.firstOrNull() ?: return

    HomeSummaryRow(
        onClick = onClick,
        modifier = modifier,
        showTopRule = showTopRule,
        leading = { AvatarStack(count = friends.size) },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .background(SoundvibeColors.Accent, CircleShape),
            )
            Text(
                text = listeningCountLabel(friends.size),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = SoundvibeColors.TextSecondary,
            )
        }

        Text(
            text = buildAnnotatedString {
                append(lead.displayName)
                lead.nowPlaying?.let { song ->
                    append(" · ")
                    // The track in the accent, the person in plain text: the row is about who
                    // is on, and the colour marks the part that changes minute to minute.
                    withStyle(SpanStyle(color = SoundvibeColors.Accent)) { append(song.title) }
                }
            },
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.38).sp,
            ),
            color = SoundvibeColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

/** "1 friend listening now" rather than "1 friends" — the row is often exactly one person. */
private fun listeningCountLabel(count: Int): String =
    if (count == 1) "1 friend listening now" else "$count friends listening now"

/**
 * Up to two overlapping striped discs. Capped at two because that is what the design draws,
 * and floored at what actually exists — showing a second disc for a single online friend would
 * contradict the count sitting next to it.
 */
@Composable
private fun AvatarStack(count: Int) {
    // Negative spacing rather than an offset on the second disc: an offset would still have
    // the row measure 68dp wide and leave a 13dp hole before the text.
    Row(horizontalArrangement = Arrangement.spacedBy(-AvatarOverlap)) {
        StripedAvatar(base = SoundvibeColors.Surface, stripe = SoundvibeColors.Accent)
        if (count > 1) {
            StripedAvatar(base = SecondAvatarBase, stripe = SecondAvatarStripe)
        }
    }
}

@Composable
private fun StripedAvatar(
    base: Color,
    stripe: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(AvatarSize)
            .clip(CircleShape)
            .diagonalStripes(base, stripe, AvatarBandWidth)
            // Drawn on top of the stripes, so the ring reads as a cut-out separating the two
            // discs rather than as part of either pattern.
            .border(2.dp, SoundvibeColors.Ink, CircleShape),
    )
}
