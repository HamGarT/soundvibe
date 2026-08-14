package com.hamgar.soundvibe.feature.nowplaying.component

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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hamgar.soundvibe.core.designsystem.component.placeholderAvatarColor
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.domain.model.Friend
import com.hamgar.soundvibe.domain.model.ShareAudience
import com.hamgar.soundvibe.feature.queue.SheetTransitionMillis

private val SheetCorner = 22.dp

/**
 * Chooses who may hear what the user is playing.
 *
 * Opened from "Who can listen" in the overflow sheet. Two things in one panel because they are
 * one decision: the mode, and — since neither useful mode means "everybody, no exceptions" — the
 * per-friend list that goes with it.
 *
 * The list is the same list under both modes, and only its *meaning* flips:
 *
 * - Under [ShareAudience.Everyone] a friend is on by default and turning them off blocks them.
 * - Under [ShareAudience.Chosen] a friend is off by default and turning them on lets them in.
 *
 * Showing one list either way is deliberate. The alternative — an "excluded" list under one
 * mode and an "included" list under the other — makes the user hold the mode in their head to
 * read it. Here the switch always answers the only question they have: can this person hear me?
 */
@Composable
fun AudienceSheet(
    visible: Boolean,
    audience: ShareAudience,
    friends: List<Friend>,
    canListen: (Friend) -> Boolean,
    onDismiss: () -> Unit,
    onAudienceChange: (ShareAudience) -> Unit,
    onFriendToggle: (Friend, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(SheetTransitionMillis)),
            exit = fadeOut(tween(SheetTransitionMillis)),
            modifier = Modifier.matchParentSize(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .clickable(onClick = onDismiss),
            )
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
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                    // Capped so a long friend list cannot push the sheet past the screen; the
                    // list scrolls inside instead of the sheet growing without limit.
                    .heightIn(max = 560.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 22.dp, end = 22.dp, top = 14.dp, bottom = 26.dp),
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(bottom = 18.dp)
                        .size(width = 44.dp, height = 4.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(SoundvibeColors.Overlay.copy(alpha = 0.18f)),
                )

                Text(
                    text = "Who can listen",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = SoundvibeColors.TextPrimary,
                )

                Spacer(Modifier.height(14.dp))

                AudienceOption(
                    label = "Everyone",
                    description = "All your friends, except anyone you turn off below.",
                    selected = audience == ShareAudience.Everyone,
                    onClick = { onAudienceChange(ShareAudience.Everyone) },
                )
                AudienceOption(
                    label = "Only chosen",
                    description = "Nobody, except the friends you turn on below.",
                    selected = audience == ShareAudience.Chosen,
                    onClick = { onAudienceChange(ShareAudience.Chosen) },
                )
                AudienceOption(
                    label = "No one",
                    description = "Nothing is shared, whatever the list says.",
                    selected = audience == ShareAudience.NoOne,
                    onClick = { onAudienceChange(ShareAudience.NoOne) },
                )

                // Under "No one" the list would be inert — every switch off, and toggling one
                // would do nothing anybody could see. Hiding it says that better than showing
                // a row of dead controls.
                if (audience != ShareAudience.NoOne) {
                    Spacer(Modifier.height(20.dp))
                    Text(
                        text = if (audience == ShareAudience.Everyone) "EXCEPTIONS" else "CHOOSE WHO",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            letterSpacing = 1.sp,
                        ),
                        color = SoundvibeColors.TextMuted,
                    )
                    Spacer(Modifier.height(6.dp))

                    if (friends.isEmpty()) {
                        Text(
                            text = "No friends yet. Add someone from the Friends tab.",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                            color = SoundvibeColors.TextSecondary,
                            modifier = Modifier.padding(vertical = 10.dp),
                        )
                    } else {
                        friends.forEach { friend ->
                            FriendToggleRow(
                                friend = friend,
                                enabled = canListen(friend),
                                onToggle = { onFriendToggle(friend, it) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AudienceOption(
    label: String,
    description: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 11.dp),
        horizontalArrangement = Arrangement.spacedBy(13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // A filled ring rather than a tick: these three are mutually exclusive, and a radio
        // reads that way where a checkbox would suggest you could pick several.
        Box(
            modifier = Modifier
                .size(19.dp)
                .clip(CircleShape)
                .background(
                    if (selected) SoundvibeColors.Accent
                    else SoundvibeColors.Overlay.copy(alpha = 0.13f),
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(SoundvibeColors.Surface),
                )
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                color = SoundvibeColors.TextPrimary,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = SoundvibeColors.TextMuted,
                modifier = Modifier.padding(top = 1.dp),
            )
        }
    }
}

@Composable
private fun FriendToggleRow(
    friend: Friend,
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggle(!enabled) }
            .padding(vertical = 11.dp),
        horizontalArrangement = Arrangement.spacedBy(13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // A flat colour disc keyed off the id, the same placeholder the friends list uses.
        // No presence dot here: this sheet is about permission, not about who is online.
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(placeholderAvatarColor(friend.id)),
        )

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = friend.displayName,
                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                color = SoundvibeColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (friend.username.isNotBlank()) {
                Text(
                    text = "@${friend.username}",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = SoundvibeColors.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        AudienceSwitch(enabled = enabled)
    }
}

/** A plain track-and-knob switch, drawn rather than pulled from Material to match the sheet. */
@Composable
private fun AudienceSwitch(enabled: Boolean) {
    Box(
        modifier = Modifier
            .size(width = 40.dp, height = 23.dp)
            .clip(RoundedCornerShape(percent = 50))
            .background(
                if (enabled) SoundvibeColors.Accent
                else SoundvibeColors.Overlay.copy(alpha = 0.16f),
            ),
        contentAlignment = if (enabled) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .padding(horizontal = 3.dp)
                .size(17.dp)
                .clip(CircleShape)
                .background(if (enabled) SoundvibeColors.Surface else SoundvibeColors.TextSecondary),
        )
    }
}
