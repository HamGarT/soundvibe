package com.hamgar.soundvibe.feature.home.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hamgar.soundvibe.core.designsystem.component.placeholderAvatarColor
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.domain.model.Friend

/** Live friends. The accent dot is the presence indicator; it is ringed in the page
 *  background colour so it stays legible where it overlaps the avatar. */
@Composable
fun ListeningNowRow(
    friends: List<Friend>,
    onFriendClick: (Friend) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = 24.dp),
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        items(friends, key = Friend::id) { friend ->
            FriendAvatar(friend = friend, onClick = { onFriendClick(friend) })
        }
    }
}

@Composable
private fun FriendAvatar(
    friend: Friend,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        // Fixed width so the names below stay on one line and the avatars keep an even
        // rhythm regardless of how long any one name is.
        modifier = modifier.width(62.dp).clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .background(placeholderAvatarColor(friend.id), CircleShape),
            )
            if (friend.isOnline) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(15.dp)
                        .background(SoundvibeColors.Accent, CircleShape)
                        .border(2.5.dp, SoundvibeColors.Ink, CircleShape),
                )
            }
        }
        Spacer(modifier = Modifier.size(9.dp))
        Text(
            text = friend.displayName,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
            color = SoundvibeColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
