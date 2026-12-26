package com.hamgar.soundvibe.feature.home.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.People
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors

/**
 * The way into Friends when nobody is playing anything.
 *
 * [ListeningNowRow] is the richer version of this door and takes over the moment there is
 * someone to name. It cannot be the only one, though: it needs a friend who is *online*, and
 * until the presence layer exists nobody ever is — which left the Friends screen unreachable
 * from Home entirely.
 *
 * Same door, plainer sign.
 */
@Composable
fun FriendsRow(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showTopRule: Boolean = false,
) {
    HomeSummaryRow(
        onClick = onClick,
        modifier = modifier,
        showTopRule = showTopRule,
        leading = {
            // Boxed to the same 34dp as the friend avatars and the Top songs icon, so all
            // three rows put their text on one left edge.
            Box(modifier = Modifier.size(34.dp), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Outlined.People,
                    contentDescription = null,
                    modifier = Modifier.size(26.dp),
                    tint = SoundvibeColors.TextSecondary,
                )
            }
        },
    ) {
        Text(
            text = "friends",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
            color = SoundvibeColors.TextSecondary,
        )
        Text(
            text = "See who's listening",
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.38).sp,
            ),
            color = SoundvibeColors.TextPrimary,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}
