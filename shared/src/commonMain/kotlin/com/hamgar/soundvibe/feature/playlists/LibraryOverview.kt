package com.hamgar.soundvibe.feature.playlists

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Album
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hamgar.soundvibe.core.designsystem.component.ArtworkFill
import com.hamgar.soundvibe.core.designsystem.component.PlusGlyph
import com.hamgar.soundvibe.core.designsystem.component.SearchField
import com.hamgar.soundvibe.core.designsystem.component.SearchGlyph
import com.hamgar.soundvibe.core.designsystem.component.LocalMiniPlayerInset
import com.hamgar.soundvibe.core.designsystem.component.filmGrain
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.domain.model.Playlist

@Composable
internal fun LibraryOverview(
    state: PlaylistsUiState,
    onOpenLikedSongs: () -> Unit,
    onOpenSongs: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenAlbums: () -> Unit,
    onPlaylistClick: (Playlist) -> Unit,
    onSearchToggle: () -> Unit,
    onQueryChange: (String) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var creating by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val ink = SoundvibeColors.TextPrimary
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(bottom = 24.dp + LocalMiniPlayerInset.current),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 18.dp, top = 40.dp, bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "LIBRARY",
                    style = MaterialTheme.typography.displayLarge.copy(fontSize = 46.sp, fontWeight = FontWeight.Black),
                    color = ink,
                    modifier = Modifier.weight(1f),
                )
                SearchGlyph(color = ink, modifier = Modifier.clickable(onClick = onSearchToggle))
                Text("→", fontSize = 42.sp, color = ink,
                    modifier = Modifier.padding(start = 16.dp).clickable(onClick = onOpenSongs))
            }
            Column(
                modifier = Modifier.padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LibraryCard("Liked Songs", if (state.likedSongsCount == 1) "1 song" else "${state.likedSongsCount} songs", Color(0xFFF477C9), Color(0xFF9A4BFF), Color(0xFF7DDCFF), Modifier.weight(1f), onOpenLikedSongs) {
                        Icon(Icons.Outlined.FavoriteBorder, null, Modifier.size(42.dp), tint = Color.Black)
                    }
                    LibraryCard("Downloads", "On this device", Color(0xFFFFE83D), Color(0xFFDFFFA4), Color(0xFFFFA66F), Modifier.weight(1f), onOpenDownloads) {
                        Icon(Icons.Outlined.Download, null, Modifier.size(42.dp), tint = Color.Black)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LibraryCard("Albums", "${state.albums.size} albums", Color(0xFFFF8A26), Color(0xFFFFD657), Color(0xFFF265C8), Modifier.weight(1f), onOpenAlbums) {
                        Icon(Icons.Outlined.Album, null, Modifier.size(42.dp), tint = Color.Black)
                    }
                    LibraryCard("Artists", "Browse artists", Color(0xFF171421), Color(0xFF8B45E9), Color(0xFF2387E8), Modifier.weight(1f), onOpenSongs, dark = true) {
                        Icon(Icons.Outlined.PersonOutline, null, Modifier.size(42.dp), tint = Color.White)
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 18.dp, top = 25.dp, bottom = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "YOUR PLAYLISTS",
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp, fontWeight = FontWeight.Black),
                    color = ink,
                    modifier = Modifier.weight(1f),
                )
                Row(modifier = Modifier.clickable { creating = true }, verticalAlignment = Alignment.CenterVertically) {
                    Text("NEW", color = ink, fontWeight = FontWeight.Bold)
                    PlusGlyph(size = 20.dp, color = ink)
                }
            }
            if (state.isSearchOpen) {
                SearchField(
                    query = state.query,
                    onQueryChange = onQueryChange,
                    placeholder = "Playlist name",
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }
        items(state.playlists, key = Playlist::id) { playlist ->
            Row(
                modifier = Modifier.fillMaxWidth().clickable { onPlaylistClick(playlist) }
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(modifier = Modifier.size(width = 82.dp, height = 58.dp).clip(RoundedCornerShape(8.dp))
                    .background(SoundvibeColors.Surface)) {
                    val cover = playlist.coverUri ?: state.crateCovers[playlist.id]
                    if (cover != null) ArtworkFill(model = cover, placeholder = {}, modifier = Modifier.fillMaxSize())
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(playlist.name, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${playlist.trackCount} tracks", style = MaterialTheme.typography.bodyMedium,
                        color = SoundvibeColors.TextSecondary)
                }
                Text("⋯", fontSize = 25.sp, color = ink)
            }
        }
    }
    if (creating) {
        AlertDialog(
            onDismissRequest = { creating = false },
            title = { Text("New playlist") },
            text = { OutlinedTextField(value = newName, onValueChange = { newName = it }, label = { Text("Name") }) },
            confirmButton = {
                TextButton(onClick = {
                    if (newName.isNotBlank()) {
                        onCreatePlaylist(newName.trim())
                        newName = ""
                        creating = false
                    }
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { creating = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun LibraryCard(
    title: String,
    subtitle: String,
    baseColor: Color,
    firstGlow: Color,
    secondGlow: Color,
    modifier: Modifier,
    onClick: () -> Unit,
    dark: Boolean = false,
    icon: @Composable () -> Unit,
) {
    val ink = if (dark) Color.White else Color.Black
    Box(
        modifier = modifier
            .height(142.dp)
            .clip(RoundedCornerShape(21.dp))
            .clickable(onClick = onClick),
    ) {
        Box(Modifier.fillMaxSize()
            .background(baseColor)
            .drawWithCache {
                val leftGlow = Brush.radialGradient(
                    colors = listOf(firstGlow, firstGlow.copy(alpha = 0f)),
                    center = Offset(0f, 0f),
                    radius = size.width * 1.2f,
                )
                val rightGlow = Brush.radialGradient(
                    colors = listOf(secondGlow, secondGlow.copy(alpha = 0f)),
                    center = Offset(size.width, size.height),
                    radius = size.width * 1.15f,
                )
                onDrawBehind {
                    drawRect(leftGlow)
                    drawRect(rightGlow)
                }
            }
            .filmGrain(enabled = true, strength = 65),
        )
        Column(
            modifier = Modifier.fillMaxSize().padding(18.dp),
            verticalArrangement = Arrangement.Bottom,
        ) {
            icon()
            Text(title, style = MaterialTheme.typography.titleLarge.copy(fontSize = 24.sp, fontWeight = FontWeight.Black),
                color = ink, maxLines = 1)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = ink.copy(alpha = 0.8f))
        }
    }
}
