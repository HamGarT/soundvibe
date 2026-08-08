package com.hamgar.soundvibe.feature.friends

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hamgar.soundvibe.core.common.formatRelativeTime
import com.hamgar.soundvibe.domain.model.Friend
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun FriendsScreen(
    modifier: Modifier = Modifier,
    viewModel: FriendsViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LazyColumn(modifier = modifier.fillMaxSize()) {
        uiState.activeSession?.let { session ->
            item {
                TuneInSessionCard(
                    hostName = session.host.displayName,
                    trackTitle = session.currentSong?.title,
                    onLeaveClick = viewModel::onLeaveClick,
                )
            }
        }

        item {
            Text(
                text = "On the turntable now",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(16.dp),
            )
        }
        items(uiState.online, key = Friend::id) { friend ->
            OnlineFriendRow(friend = friend, onListenInClick = { viewModel.onListenInClick(friend) })
        }

        item {
            Text(
                text = "Offline",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(16.dp),
            )
        }
        items(uiState.offline, key = Friend::id) { friend ->
            OfflineFriendRow(friend = friend)
        }
    }
}

@Composable
private fun TuneInSessionCard(
    hostName: String,
    trackTitle: String?,
    onLeaveClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp)
            .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text("Listening with $hostName", style = MaterialTheme.typography.titleSmall)
            Text(trackTitle ?: "—", style = MaterialTheme.typography.bodySmall)
        }
        Button(onClick = onLeaveClick) { Text("Leave") }
    }
}

@Composable
private fun OnlineFriendRow(
    friend: Friend,
    onListenInClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = friend.displayName,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = friend.nowPlaying?.title ?: "—",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (friend.isInSync) {
                Text("IN SYNC", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
        }
        TextButton(onClick = onListenInClick) { Text("Listen in") }
    }
}

@Composable
private fun OfflineFriendRow(friend: Friend, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(friend.displayName, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = friend.lastPlayedSong?.title ?: "—",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        friend.lastPlayedAt?.let {
            Text(formatRelativeTime(it), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
