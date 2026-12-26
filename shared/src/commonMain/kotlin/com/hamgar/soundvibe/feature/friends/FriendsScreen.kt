package com.hamgar.soundvibe.feature.friends

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hamgar.soundvibe.core.common.formatRelativeTime
import com.hamgar.soundvibe.core.designsystem.component.LocalMiniPlayerInset
import com.hamgar.soundvibe.core.designsystem.component.RefreshBox
import com.hamgar.soundvibe.core.designsystem.component.ChevronLeft
import com.hamgar.soundvibe.core.designsystem.component.PersonAddGlyph
import com.hamgar.soundvibe.core.designsystem.component.SectionLabel
import com.hamgar.soundvibe.core.designsystem.component.placeholderAvatarColor
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.feature.nowplaying.component.DangerRed
import com.hamgar.soundvibe.domain.model.Friend
import com.hamgar.soundvibe.domain.model.FriendRequest
import com.hamgar.soundvibe.domain.model.Account
import com.hamgar.soundvibe.domain.model.PlaybackState
import coil3.compose.SubcomposeAsyncImage
import org.koin.compose.viewmodel.koinViewModel

private val PageMargin = 22.dp

private val AvatarSize = 50.dp
private val ListeningAvatarSize = 74.dp
private val ListeningTileWidth = 108.dp

/** The record in the tune-in card, and the coloured label at its centre. */
/**
 * The avatar ring colour when a friend is listening but not synced with you.
 *
 * A literal rather than a theme token: the scheme has no "live" colour, and this one must not
 * follow the accent — the accent already means *in sync with you*, and a ring that matched it
 * for everyone would erase the distinction between the two states.
 */
private val LiveGreen = Color(0xFF4ADE80)

/** The stale-roster notice. A caution, not a failure — see StaleNotice. */
private val StaleAmber = Color(0xFFE0A458)

/** Rows go to 55% wholesale rather than each text picking a dimmer colour: offline is a state
 *  of the whole row, and fading it as one keeps the internal hierarchy intact. */
private const val OfflineAlpha = 0.55f

/**
 * Friends, as presence. People listening now appear in a horizontal row with their song and
 * avatar. The quieter offline rows retain their last-played details below.
 *
 * [onSentRequests] pushes the page for requests this user sent — offered from here because
 * this is where they were sent from, and shown only when there are any.
 *
 * [onAddFriend] is **not wired to anything**. The design puts a person glyph in the header and
 * there is no add-friend flow behind it yet; it is a parameter so that wiring it later needs
 * no change here, following the same convention as `PlaylistDetailScreen`'s `onAddTracks`.
 */
@Composable
fun FriendsScreen(
    onBack: (() -> Unit)?,
    onOpenSession: () -> Unit,
    onOpenNowPlaying: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    onAddFriend: () -> Unit = {},
    onSentRequests: () -> Unit = {},
    viewModel: FriendsViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    // Keep the joined host reachable even if the presence roster briefly drops them.
    val listeningFriends = uiState.online.toMutableList().apply {
        uiState.activeSession?.let { session ->
            if (none { it.id == session.host.id }) {
                add(session.host.copy(nowPlaying = session.currentSong))
            }
        }
    }
    val offlineFriends = uiState.offline.filterNot { it.id == uiState.activeSession?.host?.id }

    Column(modifier = modifier.fillMaxSize().padding(contentPadding)) {
        FriendsHeader(
            onBack = onBack,
            handle = uiState.selfAccount?.handle,
            onAddFriend = {
                onAddFriend()
                viewModel.onAddFriendClick()
            },
        )

        if (uiState.addSheetOpen) {
            AddFriendDialog(
                handle = uiState.handleInput,
                isSubmitting = uiState.isSubmitting,
                canSubmit = uiState.canSubmitHandle,
                message = uiState.addMessage,
                failed = uiState.addFailed,
                onHandleChange = viewModel::onHandleChange,
                onSubmit = viewModel::onSubmitHandle,
                onDismiss = viewModel::onAddSheetDismiss,
            )
        }

        uiState.pendingRemoval?.let { friend ->
            RemoveFriendDialog(
                friend = friend,
                onConfirm = viewModel::onRemoveConfirm,
                onDismiss = viewModel::onRemoveDismiss,
            )
        }

        // Pull down to re-ask the server who is online. The roster also ticks on its own in
        // the background, but presence is the kind of thing people check *now* — and a screen
        // whose only refresh is a timer gives them nothing to do but wait for it.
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
                    // Room for the floating transport drawn over this list.
                    bottom = 40.dp + LocalMiniPlayerInset.current,
                ),
            ) {
                // Above everything, inside the list rather than pinned: it is a note about how
                // fresh what follows is, so it belongs at the head of that content and should
                // scroll away with it.
                uiState.refreshError?.let { message ->
                    item { StaleNotice(message) }
                }

                item {
                    SectionLabel(
                        "Listening now",
                        modifier = Modifier.padding(bottom = 14.dp),
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(end = PageMargin),
                    ) {
                        item(key = "your_turn") {
                            YourTurnTile(
                                account = uiState.selfAccount,
                                playback = uiState.selfPlayback,
                                onOpen = if (uiState.activeSession != null) onOpenSession else onOpenNowPlaying,
                            )
                        }
                        items(listeningFriends, key = Friend::id) { friend ->
                            ListeningFriendTile(
                                friend = friend,
                                isTunedIn = uiState.activeSession?.host?.id == friend.id,
                                onOpen = {
                                    if (uiState.activeSession?.host?.id == friend.id) {
                                        onOpenSession()
                                    } else {
                                        viewModel.onListenInClick(friend, onOpenSession)
                                    }
                                },
                                onLongPress = { viewModel.onFriendLongPress(friend) },
                            )
                        }
                    }
                }

                // Only when there is something there. A permanent entry to an empty screen is
                // a permanent reminder of nothing, and this page is about what is playing.
                if (uiState.sentRequestCount > 0) {
                    item {
                        SentRequestsRow(
                            count = uiState.sentRequestCount,
                            onClick = onSentRequests,
                        )
                    }
                }

                if (uiState.requests.isNotEmpty()) {
                    item {
                        SectionLabel(
                            "Wants to be friends",
                            modifier = Modifier.padding(bottom = 6.dp),
                        )
                    }
                    items(uiState.requests, key = FriendRequest::friendshipId) { request ->
                        FriendRequestRow(
                            request = request,
                            onAccept = { viewModel.onAcceptRequest(request.friendshipId) },
                            onReject = { viewModel.onRejectRequest(request.friendshipId) },
                        )
                    }
                }

                // Nobody yet, and nothing pending: say how to fix that rather than showing a blank
                // page. The handle is the whole mechanism, so it is what the copy points at.
                if (!uiState.hasAnybody && uiState.requests.isEmpty() && !uiState.isLoading) {
                    item { EmptyFriends(onAddFriend = viewModel::onAddFriendClick) }
                }

                if (offlineFriends.isNotEmpty()) {
                    item {
                        SectionLabel(
                            "Offline",
                            modifier = Modifier.padding(top = 26.dp, bottom = 6.dp),
                        )
                    }
                    items(offlineFriends, key = Friend::id) { friend ->
                        OfflineFriendRow(
                            friend = friend,
                            onLongPress = { viewModel.onFriendLongPress(friend) },
                        )
                    }
                }
            }
        }
    }
}

/**
 * The "this may be stale" line above the roster.
 *
 * Warm amber rather than the delete red used elsewhere: nothing has gone wrong with the user's
 * data, and a red banner over a list of friends reads as something being broken about *them*.
 * It is a caveat on the list's freshness, so it is drawn as an aside — a tinted strip the width
 * of the content — and not as a dialog demanding to be dismissed. There is nothing to dismiss:
 * pulling again is the answer, and a successful refresh from any source clears it.
 */
@Composable
private fun StaleNotice(message: String) {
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
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
            color = SoundvibeColors.TextSecondary,
        )
    }
}

@Composable
private fun FriendsHeader(onBack: (() -> Unit)?, handle: String?, onAddFriend: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = PageMargin, end = PageMargin, top = 18.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        // No chevron on a tab. The spacer keeps the handle optically centred against the
        // person glyph on the other side, which is what the arrow used to balance.
        if (onBack != null) {
            ChevronLeft(modifier = Modifier.clickable(onClick = onBack))
        } else {
            Box(modifier = Modifier.size(22.dp))
        }
        Text(
            text = handle ?: "My tag",
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = SoundvibeColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f),
        )
        PersonAddGlyph(
            size = 22.dp,
            color = SoundvibeColors.TextSecondary,
            modifier = Modifier.clickable(onClick = onAddFriend),
        )
    }
}

@Composable
private fun YourTurnTile(account: Account?, playback: PlaybackState, onOpen: () -> Unit) {
    val song = playback.currentSong.takeIf { playback.isPlaying }
    val name = account?.displayName?.takeIf(String::isNotBlank) ?: account?.username ?: "You"
    Column(
        modifier = Modifier
            .size(width = ListeningTileWidth, height = 172.dp)
            .clickable(onClick = onOpen),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(49.dp)
                .clip(RoundedCornerShape(15.dp))
                .background(SoundvibeColors.CardRaisedTop)
                .padding(horizontal = 9.dp, vertical = 5.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = song?.let { "♪ ${it.title}" } ?: "Your turn",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                color = SoundvibeColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = song?.artist ?: "Play a song",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = SoundvibeColors.TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            modifier = Modifier
                .padding(top = 9.dp)
                .size(ListeningAvatarSize)
                .border(
                    2.dp,
                    if (song != null) SoundvibeColors.Accent else SoundvibeColors.TextMuted,
                    CircleShape,
                )
                .padding(4.dp)
                .clip(CircleShape)
                .background(placeholderAvatarColor(account?.id ?: "self")),
            contentAlignment = Alignment.Center,
        ) {
            AvatarInitials(avatarInitials(name))
        }
        Text(
            text = "Your turn",
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
            color = SoundvibeColors.TextPrimary,
            maxLines = 1,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ListeningFriendTile(
    friend: Friend,
    isTunedIn: Boolean,
    onOpen: () -> Unit,
    onLongPress: () -> Unit,
) {
    val ringColor = if (friend.isInSync || isTunedIn) SoundvibeColors.Accent else LiveGreen
    Column(
        modifier = Modifier
            .size(width = ListeningTileWidth, height = 172.dp)
            .combinedClickable(
                onClickLabel = if (isTunedIn) "Open listening session" else "Listen with ${friend.displayName}",
                onLongClickLabel = "Remove ${friend.displayName}",
                onClick = onOpen,
                onLongClick = onLongPress,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(49.dp)
                .clip(RoundedCornerShape(15.dp))
                .background(SoundvibeColors.CardRaisedTop)
                .padding(horizontal = 9.dp, vertical = 5.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = friend.nowPlaying?.let { "♪ ${it.title}" } ?: "Listening together",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                color = SoundvibeColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = friend.nowPlaying?.artist.orEmpty(),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = SoundvibeColors.TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            modifier = Modifier
                .padding(top = 9.dp)
                .size(ListeningAvatarSize)
                .border(2.dp, ringColor, CircleShape)
                .padding(4.dp)
                .clip(CircleShape)
                .background(placeholderAvatarColor(friend.id)),
            contentAlignment = Alignment.Center,
        ) {
            val initials = avatarInitials(friend.displayName)
            if (friend.avatarUrl != null) {
                SubcomposeAsyncImage(
                    model = friend.avatarUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    loading = { AvatarInitials(initials) },
                    error = { AvatarInitials(initials) },
                )
            } else {
                AvatarInitials(initials)
            }
        }
        Text(
            text = friend.displayName,
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
            color = SoundvibeColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
        )
        if (isTunedIn) {
            Text(
                text = "TOGETHER",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 0.7.sp),
                color = SoundvibeColors.Accent,
            )
        }
    }
}

private fun avatarInitials(name: String): String = name.trim().split(' ')
    .filter(String::isNotBlank)
    .take(2)
    .mapNotNull(String::firstOrNull)
    .joinToString("")
    .uppercase()

@Composable
private fun AvatarInitials(initials: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
            text = initials,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = SoundvibeColors.TextPrimary,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun OfflineFriendRow(friend: Friend, onLongPress: () -> Unit) {
    Column(modifier = Modifier.alpha(OfflineAlpha)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(onClick = {}, onLongClick = onLongPress)
                .padding(vertical = 13.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(AvatarSize)
                    .clip(CircleShape)
                    .background(placeholderAvatarColor(friend.id)),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = friend.displayName,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = SoundvibeColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    // Omitted rather than shown as a dash when there is nothing to report:
                    // "Last played —" is a row pretending to carry information.
                    text = friend.lastPlayedSong?.let { "Last played ${it.title}" }.orEmpty(),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                    color = SoundvibeColors.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 3.dp),
                )
            }
            friend.lastPlayedAt?.let {
                Text(
                    text = formatRelativeTime(it),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        letterSpacing = 0.sp,
                    ),
                    color = SoundvibeColors.TextMuted,
                )
            }
        }
        RowDivider(alpha = 0.05f)
    }
}

/** The row actions: an outlined mono pill, never a filled button. Several of them down a list
 *  would otherwise turn the page into a column of buttons with names attached. */
@Composable
private fun PillButton(label: String, color: Color, onClick: () -> Unit) {
    Text(
        text = label.uppercase(),
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 1.sp),
        color = color,
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .border(1.dp, color.copy(alpha = 0.4f), RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
    )
}

@Composable
private fun RowDivider(alpha: Float) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(SoundvibeColors.Overlay.copy(alpha = alpha)),
    )
}

/**
 * Adding someone by handle.
 *
 * A handle is the only way in: there is no directory to browse and no search by name, so the
 * flow is deliberately "ask your friend what theirs is". That also means a typo is the most
 * likely outcome, which is why the error for an unknown handle is spelled out rather than
 * generic.
 */
@Composable
private fun AddFriendDialog(
    handle: String,
    isSubmitting: Boolean,
    canSubmit: Boolean,
    message: String?,
    failed: Boolean,
    onHandleChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add a friend") },
        text = {
            Column {
                OutlinedTextField(
                    value = handle,
                    onValueChange = onHandleChange,
                    label = { Text("Handle") },
                    prefix = { Text("@") },
                    singleLine = true,
                    enabled = !isSubmitting,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    modifier = Modifier.fillMaxWidth(),
                )
                message?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        // Success stays in the dialog too, so sending several requests in a
                        // row does not feel like nothing happened.
                        color = if (failed) MaterialTheme.colorScheme.error else SoundvibeColors.TextSecondary,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onSubmit, enabled = canSubmit) {
                Text(if (isSubmitting) "Sending…" else "Send request")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSubmitting) { Text("Close") }
        },
    )
}

/** An incoming request, with the two answers it can have. */
@Composable
private fun FriendRequestRow(
    request: FriendRequest,
    onAccept: () -> Unit,
    onReject: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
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
        TextButton(onClick = onReject) { Text("Ignore", color = SoundvibeColors.TextMuted) }
        TextButton(onClick = onAccept) { Text("Accept", color = SoundvibeColors.Accent) }
    }
}

/**
 * The way to the requests you sent.
 *
 * A single line rather than a section of rows: what matters here is only that some are
 * outstanding, and the actual list —with the cancel button on each— is a page of its own so
 * that a roster about what people are playing does not turn into a list of who is ignoring you.
 */
@Composable
private fun SentRequestsRow(count: Int, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 14.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .background(SoundvibeColors.TextPrimary.copy(alpha = 0.05f))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = if (count == 1) "1 request waiting on a reply" else "$count requests waiting on a reply",
            style = MaterialTheme.typography.bodyMedium,
            color = SoundvibeColors.TextSecondary,
        )
        Text(
            text = "View",
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = SoundvibeColors.Accent,
        )
    }
}

/**
 * Confirms unfriending.
 *
 * Says what actually happens, because "remove" alone leaves the two questions people have
 * unanswered: whether the other person is told (they are not, they simply stop appearing) and
 * whether it can be undone (only by asking again). The listening permission going both ways is
 * the part that matters most — it is the whole reason a friendship exists in this app.
 *
 * An AlertDialog like the add sheet next to it: it draws in its own window, so the floating
 * mini player cannot end up on top of it.
 */
@Composable
private fun RemoveFriendDialog(friend: Friend, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        // The handle, because that is what identifies a person unambiguously — two friends can
        // share a display name. Falls back to the name when the roster has no handle yet.
        title = { Text("Remove ${friend.username.takeIf { it.isNotBlank() }?.let { "@$it" } ?: friend.displayName}?") },
        text = {
            Text(
                "You stop seeing what they play and they stop seeing you. They are not told. " +
                    "You can add each other again later.",
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text("Remove", color = DangerRed) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

/** Shown when there is nobody yet — which is everybody's first visit. */
@Composable
private fun EmptyFriends(onAddFriend: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 60.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "No friends yet",
            style = MaterialTheme.typography.titleMedium,
            color = SoundvibeColors.TextPrimary,
        )
        Text(
            text = "Ask a friend for their tag and add them here. Yours is at the top of this screen.",
            style = MaterialTheme.typography.bodyMedium,
            color = SoundvibeColors.TextSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp, start = 24.dp, end = 24.dp),
        )
        TextButton(onClick = onAddFriend, modifier = Modifier.padding(top = 12.dp)) {
            Text("Add a friend", color = SoundvibeColors.Accent)
        }
    }
}
