package com.hamgar.soundvibe.feature.onlinesearch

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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hamgar.soundvibe.core.designsystem.component.ArtworkImage
import com.hamgar.soundvibe.core.designsystem.component.LocalMiniPlayerInset
import com.hamgar.soundvibe.core.designsystem.component.ScreenHeader
import com.hamgar.soundvibe.core.designsystem.component.SearchField
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.model.artwork
import org.koin.compose.viewmodel.koinViewModel

/** Page margin, matching the design's 22px gutter. */
private val PageMargin = 22.dp

/**
 * Internet search: a field, and everything YouTube Music has that matches it.
 *
 * Structure mirrors Songs — pinned header, pinned field, results below — because the two
 * screens answer the same kind of question in the same kind of way, and a second layout to
 * learn would be a cost with no upside. What differs is the middle: no sort chips, no
 * selection mode, no rescan, and states for "asking" and "could not ask", which a local
 * filter has no need for.
 *
 * The whole page takes the IME inset (the root Scaffold deliberately does not): this screen
 * exists to be typed into, so its list shrinking above the keyboard is the point rather than
 * an exception.
 */
@Composable
fun OnlineSearchScreen(
    onBack: () -> Unit,
    currentSongId: String?,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    viewModel: OnlineSearchViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Column(modifier = modifier.fillMaxSize().imePadding()) {
        ScreenHeader(title = "Online search", onBack = onBack)

        // Pinned under the header for the same reason the Songs field is: results scrolling
        // their own query out of sight is a field you have to hunt for to change.
        SearchField(
            query = uiState.query,
            onQueryChange = viewModel::onQueryChange,
            placeholder = "Search YouTube Music",
            modifier = Modifier.padding(horizontal = PageMargin).padding(top = 12.dp),
        )

        when {
            uiState.isSearching -> CenteredMessage { CircularProgressIndicator() }

            uiState.hasError -> CenteredMessage {
                Text(
                    text = "Couldn't reach YouTube Music. Check your connection and try again.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SoundvibeColors.TextSecondary,
                    textAlign = TextAlign.Center,
                )
            }

            uiState.results.isEmpty() -> CenteredMessage {
                Text(
                    // Not asking yet and finding nothing are different sentences — see
                    // OnlineSearchUiState.
                    text = if (uiState.hasSearched) {
                        "Nothing matches \u201C${uiState.query.trim()}\u201D."
                    } else {
                        "Type at least two characters to search for music."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = SoundvibeColors.TextSecondary,
                    textAlign = TextAlign.Center,
                )
            }

            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    top = 16.dp,
                    // Room for the floating transport drawn over this list.
                    bottom = 24.dp + LocalMiniPlayerInset.current,
                ),
            ) {
                items(uiState.results, key = Song::id) { song ->
                    Column(modifier = Modifier.padding(horizontal = PageMargin)) {
                        OnlineResultRow(
                            song = song,
                            isCurrent = song.id == currentSongId && isPlaying,
                            onClick = { viewModel.onSongClick(song) },
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(SoundvibeColors.Overlay.copy(alpha = 0.07f)),
                        )
                    }
                }
            }
        }
    }
}

/**
 * One result: artwork, title, artist — and nothing the search response did not know.
 *
 * Deliberately not [com.hamgar.soundvibe.feature.songs.component.SongListRow]: that row's
 * second line is the *album* and its third the format/bitrate/size, and an online result has
 * no album, no file size and an unknown container until it plays. Showing "0 B · OTHER"
 * under a search hit would be a row telling the truth about fields that mean nothing here.
 */
@Composable
private fun OnlineResultRow(
    song: Song,
    isCurrent: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 11.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ArtworkImage(model = song.artwork, size = 46.dp, cornerRadius = 9.dp)

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = if (isCurrent) SoundvibeColors.Accent else SoundvibeColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = song.artist,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                color = SoundvibeColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

/** Centers one line of content in the space where the list would be. */
@Composable
private fun CenteredMessage(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 48.dp),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}
