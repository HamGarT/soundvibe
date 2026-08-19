package com.hamgar.soundvibe.feature.friends.sent

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hamgar.soundvibe.core.designsystem.component.ChevronLeft
import com.hamgar.soundvibe.core.designsystem.component.LocalMiniPlayerInset
import com.hamgar.soundvibe.core.designsystem.component.RefreshBox
import com.hamgar.soundvibe.core.designsystem.component.placeholderAvatarColor
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.domain.model.FriendRequest
import org.koin.compose.viewmodel.koinViewModel

private val PageMargin = 22.dp
private val AvatarSize = 42.dp

/** The stale-list notice, matching the friends page. A caution, not a failure. */
private val StaleAmber = Color(0xFFE0A458)

/**
 * The requests you sent and nobody has answered.
 *
 * Its own page rather than a section of Friends, because the friends page is a list of what
 * people are *playing* and this is a list of silence. Pushed over it, reached from a single
 * line that only appears when there is something here — a permanent entry to an empty screen
 * is a permanent reminder of nothing.
 *
 * The only action is cancelling, and it is the reason the screen exists: a request sent to a
 * mistyped handle cannot otherwise be taken back, and the pair stays stuck because a second
 * request collides with the unique index on the pair.
 */
@Composable
fun SentRequestsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    viewModel: SentRequestsViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Column(modifier = modifier.fillMaxSize().padding(contentPadding)) {
        Header(onBack = onBack)

        RefreshBox(
            isRefreshing = uiState.isLoading,
            onRefresh = viewModel::refresh,
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = PageMargin,
                    end = PageMargin,
                    top = 16.dp,
                    bottom = 40.dp + LocalMiniPlayerInset.current,
                ),
            ) {
                uiState.error?.let { message ->
                    item { Notice(message) }
                }

                if (uiState.isEmpty) {
                    item { EmptySentRequests() }
                }

                items(uiState.requests, key = FriendRequest::friendshipId) { request ->
                    SentRequestRow(
                        request = request,
                        isCancelling = request.friendshipId in uiState.cancelling,
                        onCancel = { viewModel.onCancel(request.friendshipId) },
                    )
                }
            }
        }
    }
}

@Composable
private fun Header(onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = PageMargin, end = PageMargin, top = 18.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        ChevronLeft(modifier = Modifier.clickable(onClick = onBack))
        Text(
            text = "Sent requests",
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = SoundvibeColors.TextPrimary,
        )
        // Balances the chevron so the title stays optically centred, as on Friends.
        Box(modifier = Modifier.size(22.dp))
    }
}

/**
 * One person who has not answered yet.
 *
 * No timestamp: how long ago you asked is the part that reads as a scoreboard, and it changes
 * nothing about the only decision on offer.
 */
@Composable
private fun SentRequestRow(
    request: FriendRequest,
    isCancelling: Boolean,
    onCancel: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(AvatarSize)
                .clip(CircleShape)
                .background(placeholderAvatarColor(request.userId)),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = request.displayName,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                color = SoundvibeColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = request.handle,
                style = MaterialTheme.typography.bodySmall,
                color = SoundvibeColors.TextMuted,
            )
        }
        TextButton(onClick = onCancel, enabled = !isCancelling) {
            Text(
                text = if (isCancelling) "Cancelling…" else "Cancel",
                color = if (isCancelling) SoundvibeColors.TextMuted else SoundvibeColors.Accent,
            )
        }
    }
}

/**
 * Shown when nothing is outstanding.
 *
 * Reachable even with an empty list, because a request can be answered while this page is
 * open — so it has to say something better than a blank page when the last row disappears.
 */
@Composable
private fun EmptySentRequests() {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 60.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "Nothing waiting",
            style = MaterialTheme.typography.titleMedium,
            color = SoundvibeColors.TextPrimary,
        )
        Text(
            text = "Requests you send show up here until they are answered.",
            style = MaterialTheme.typography.bodyMedium,
            color = SoundvibeColors.TextSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp, start = 24.dp, end = 24.dp),
        )
    }
}

/** Same shape as the friends page's stale notice, so the two read as one language. */
@Composable
private fun Notice(message: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 14.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(StaleAmber.copy(alpha = 0.12f))
            .padding(horizontal = 14.dp, vertical = 11.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(StaleAmber),
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = SoundvibeColors.TextSecondary,
        )
    }
}
