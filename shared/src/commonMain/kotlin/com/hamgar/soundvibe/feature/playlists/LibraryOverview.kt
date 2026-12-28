package com.hamgar.soundvibe.feature.playlists

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Album
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hamgar.soundvibe.core.designsystem.component.ArtworkFill
import com.hamgar.soundvibe.core.designsystem.component.ChevronRight
import com.hamgar.soundvibe.core.designsystem.component.LocalMiniPlayerInset
import com.hamgar.soundvibe.core.designsystem.component.PlusGlyph
import com.hamgar.soundvibe.core.designsystem.component.SearchField
import com.hamgar.soundvibe.core.designsystem.component.SearchGlyph
import com.hamgar.soundvibe.core.designsystem.component.filmGrain
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.domain.model.Playlist

// Playlist stack sizing.
private val StackWidth = 214.dp
private val StackHeight = 198.dp
private val CoverWidth = 172.dp
private val CoverHeight = 182.dp

private val CoverShape = RoundedCornerShape(10.dp)
private val ShortcutShape = RoundedCornerShape(16.dp)

@Composable
internal fun LibraryOverview(
    state: PlaylistsUiState,
    onOpenLikedSongs: () -> Unit,
    onOpenSongs: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenAlbums: () -> Unit,
    onOpenPlaylistShelf: () -> Unit,
    onPlaylistClick: (Playlist) -> Unit,
    onSearchToggle: () -> Unit,
    onQueryChange: (String) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var creating by rememberSaveable { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp + LocalMiniPlayerInset.current),
    ) {
        item(key = "title") {
            LibraryHeader(onSearchToggle = onSearchToggle, onOpenSongs = onOpenSongs)
        }
        item(key = "shortcuts") {
            ShortcutGrid(
                onOpenLikedSongs = onOpenLikedSongs,
                onOpenDownloads = onOpenDownloads,
                onOpenAlbums = onOpenAlbums,
                onOpenArtists = onOpenSongs,
            )
        }
        item(key = "playlistsHeader") {
            PlaylistsHeader(onOpenPlaylistShelf = onOpenPlaylistShelf, onNewClick = { creating = true })
        }
        if (state.isSearchOpen) {
            item(key = "search") {
                SearchField(
                    query = state.query,
                    onQueryChange = onQueryChange,
                    placeholder = "Playlist name",
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }
        item(key = "playlists") {
            if (state.playlists.isEmpty()) {
                Text(
                    text = if (state.query.isBlank()) {
                        "No playlists yet. Tap NEW to make one."
                    } else {
                        "No playlists match “${state.query}”."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = SoundvibeColors.TextSecondary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 24.dp),
                )
            } else {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    items(state.playlists, key = Playlist::id) { playlist ->
                        val trackCovers = state.crateStackCovers[playlist.id].orEmpty()
                        val customCover = playlist.coverUri
                        PlaylistStackCard(
                            playlist = playlist,
                            frontCover = customCover
                                ?: trackCovers.firstOrNull()
                                ?: state.crateCovers[playlist.id],
                            behindCovers = if (customCover != null) trackCovers else trackCovers.drop(1),
                            onClick = { onPlaylistClick(playlist) },
                        )
                    }
                }
            }
        }
    }

    if (creating) {
        NewPlaylistDialog(
            onDismiss = { creating = false },
            onCreate = { name ->
                onCreatePlaylist(name)
                creating = false
            },
        )
    }
}

@Composable
private fun LibraryHeader(
    onSearchToggle: () -> Unit,
    onOpenSongs: () -> Unit,
) {
    val ink = SoundvibeColors.TextPrimary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 8.dp, top = 40.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "LIBRARY",
            style = MaterialTheme.typography.displayLarge.copy(
                fontSize = 46.sp,
                fontWeight = FontWeight.Black,
            ),
            color = ink,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        IconButton(
            onClick = onSearchToggle,
            modifier = Modifier.semantics { contentDescription = "Search playlists" },
        ) {
            SearchGlyph(color = ink)
        }
        IconButton(onClick = onOpenSongs) {
            Icon(Icons.Outlined.LibraryMusic, contentDescription = "All songs", tint = ink)
        }
    }
}

@Composable
private fun ShortcutGrid(
    onOpenLikedSongs: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenAlbums: () -> Unit,
    onOpenArtists: () -> Unit,
) {
    Column(
        modifier = Modifier.padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ShortcutCard(
                title = "Liked",
                icon = Icons.Outlined.FavoriteBorder,
                baseColor = Color(0xFFF477C9),
                firstGlow = Color(0xFF9A4BFF),
                secondGlow = Color(0xFF7DDCFF),
                onClick = onOpenLikedSongs,
                modifier = Modifier.weight(1f),
            )
            ShortcutCard(
                title = "Downloads",
                icon = Icons.Outlined.Download,
                baseColor = Color(0xFFFFE83D),
                firstGlow = Color(0xFFDFFFA4),
                secondGlow = Color(0xFFFFA66F),
                onClick = onOpenDownloads,
                modifier = Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ShortcutCard(
                title = "Albums",
                icon = Icons.Outlined.Album,
                baseColor = Color(0xFFFF8A26),
                firstGlow = Color(0xFFFFD657),
                secondGlow = Color(0xFFF265C8),
                onClick = onOpenAlbums,
                modifier = Modifier.weight(1f),
            )
            ShortcutCard(
                title = "Artists",
                icon = Icons.Outlined.PersonOutline,
                baseColor = Color(0xFF171421),
                firstGlow = Color(0xFF8B45E9),
                secondGlow = Color(0xFF2387E8),
                onClick = onOpenArtists,
                modifier = Modifier.weight(1f),
                contentColor = Color.White,
            )
        }
    }
}

@Composable
private fun PlaylistsHeader(onOpenPlaylistShelf: () -> Unit, onNewClick: () -> Unit) {
    val ink = SoundvibeColors.TextPrimary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 8.dp, top = 20.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f)
                .heightIn(min = 48.dp)
                .clickable(role = Role.Button, onClick = onOpenPlaylistShelf),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = "YOUR PLAYLISTS",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Black,
                ),
                color = ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            ChevronRight(size = 16.dp, color = ink)
        }
        TextButton(
            onClick = onNewClick,
            colors = ButtonDefaults.textButtonColors(contentColor = ink),
        ) {
            Text("NEW", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Black, fontSize = 12.sp))
            PlusGlyph(size = 12.dp, color = ink)
        }
    }
}

@Composable
private fun NewPlaylistDialog(
    onDismiss: () -> Unit,
    onCreate: (String) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf("") }
    val trimmed = name.trim()
    val submit = { if (trimmed.isNotEmpty()) onCreate(trimmed) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New playlist") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Name") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { submit() }),
            )
        },
        confirmButton = {
            TextButton(onClick = submit, enabled = trimmed.isNotEmpty()) { Text("Create") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun ShortcutCard(
    title: String,
    icon: ImageVector,
    baseColor: Color,
    firstGlow: Color,
    secondGlow: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentColor: Color = Color.Black,
) {
    Box(
        modifier = modifier
            .height(60.dp)
            .clip(ShortcutShape)
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(baseColor)
                .drawWithCache {
                    val leftGlow = Brush.radialGradient(
                        colors = listOf(firstGlow, firstGlow.copy(alpha = 0f)),
                        center = Offset.Zero,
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
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(24.dp), tint = contentColor)
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun PlaylistStackCard(
    playlist: Playlist,
    frontCover: Any?,
    behindCovers: List<Any>,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(StackWidth)
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        CoverStack(
            frontCover = frontCover,
            behindCovers = behindCovers,
            stackCount = playlist.trackCount.coerceIn(1, 3),
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = playlist.name,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = SoundvibeColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = if (playlist.trackCount == 1) "1 track" else "${playlist.trackCount} tracks",
            style = MaterialTheme.typography.bodySmall,
            color = SoundvibeColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun CoverStack(
    frontCover: Any?,
    behindCovers: List<Any>,
    stackCount: Int,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.size(StackWidth, StackHeight)) {
        if (stackCount == 3) {
            CoverArt(
                cover = behindCovers.getOrNull(1) ?: frontCover,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(x = (-12).dp, y = 6.dp)
                    .graphicsLayer { rotationZ = -7f },
            )
        }
        if (stackCount >= 2) {
            CoverArt(
                cover = behindCovers.firstOrNull() ?: frontCover,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(x = 12.dp, y = 6.dp)
                    .graphicsLayer { rotationZ = 7f },
            )
        }
        CoverArt(
            cover = frontCover,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = 14.dp),
        )
    }
}

@Composable
private fun CoverArt(
    cover: Any?,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(CoverWidth, CoverHeight)
            .clip(CoverShape)
            .background(SoundvibeColors.Surface)
            .border(1.dp, SoundvibeColors.TextPrimary.copy(alpha = 0.14f), CoverShape),
    ) {
        if (cover != null) {
            ArtworkFill(model = cover, placeholder = {}, modifier = Modifier.fillMaxSize())
        }
    }
}
