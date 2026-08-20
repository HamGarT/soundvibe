package com.hamgar.soundvibe.feature.playlists.component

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hamgar.soundvibe.core.common.formatDuration
import com.hamgar.soundvibe.core.designsystem.component.ArtworkImage
import com.hamgar.soundvibe.core.designsystem.component.LocalMiniPlayerInset
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.domain.model.Album
import com.hamgar.soundvibe.domain.model.Playlist

/**
 * The list layout for both shelves — the counterpart to the mosaic and the album grid.
 *
 * Deliberately the Songs list's row and not a smaller mosaic: 46dp of artwork, the name, a
 * line under it, a figure on the right. Someone who switches to list mode is looking for a
 * name they already have in mind, and the row that the rest of the app uses for exactly that
 * is the one their eye is trained on. A second list shape would be a second thing to learn for
 * no gain.
 *
 * Kept out of the panes because it belongs to neither: one row per kind, one list each, and
 * both read the same geometry from here.
 */
private val RowPadding = PaddingValues(horizontal = 22.dp)

@Composable
internal fun CratesList(
    crates: List<Playlist>,
    isSearching: Boolean,
    onClick: (Playlist) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (crates.isEmpty()) {
        EmptyShelf(
            message = if (isSearching) "No crates match that." else "No crates yet.",
            modifier = modifier,
        )
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp + LocalMiniPlayerInset.current),
    ) {
        items(crates, key = Playlist::id) { crate ->
            ShelfRow(
                cover = crate.coverUri,
                title = crate.name,
                subtitle = trackCountLabel(crate.trackCount),
                trailing = null,
                onClick = { onClick(crate) },
            )
        }
    }
}

@Composable
internal fun AlbumsList(
    albums: List<Album>,
    isSearching: Boolean,
    onAlbumClick: (Album) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (albums.isEmpty()) {
        EmptyShelf(
            message = if (isSearching) "No albums match that." else "No albums yet.",
            modifier = modifier,
        )
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp + LocalMiniPlayerInset.current),
    ) {
        items(albums, key = Album::id) { album ->
            ShelfRow(
                cover = album.cover,
                title = album.title,
                // The artist leads and the count follows it: on this shelf the second line
                // answers "whose record is this", and the number of tracks is a detail of the
                // same sentence rather than a line of its own.
                subtitle = "${album.artist} · ${trackCountLabel(album.songs.size)}",
                trailing = formatDuration(album.songs.sumOf { it.durationMs }),
                onClick = { onAlbumClick(album) },
            )
        }
    }
}

private fun trackCountLabel(count: Int): String =
    if (count == 1) "1 track" else "$count tracks"

/**
 * One row, in the Songs list's shape.
 *
 * [trailing] is optional because the two shelves have different amounts to say on the right: an
 * album has a running time, and a crate's is the sum of tracks that live somewhere else and may
 * not all be on the device — a figure that would sometimes be wrong is worse than no figure.
 */
@Composable
private fun ShelfRow(
    cover: Any?,
    title: String,
    subtitle: String,
    trailing: String?,
    onClick: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(RowPadding)
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ArtworkImage(model = cover, size = 46.dp, cornerRadius = 9.dp)

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = SoundvibeColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = SoundvibeColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }

            if (trailing != null) {
                Text(
                    text = trailing,
                    style = MaterialTheme.typography.labelSmall,
                    color = SoundvibeColors.TextSecondary,
                )
            }
        }

        // The hairline stops short of the edge on the left, under the text rather than under
        // the artwork, so the covers read as a column of their own.
        Box(
            modifier = Modifier
                .padding(start = 22.dp + 46.dp + 14.dp, end = 22.dp)
                .fillMaxWidth()
                .height(1.dp)
                .background(SoundvibeColors.Overlay.copy(alpha = 0.07f)),
        )
    }
}
