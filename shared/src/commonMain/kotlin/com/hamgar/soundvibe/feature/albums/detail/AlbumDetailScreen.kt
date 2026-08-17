package com.hamgar.soundvibe.feature.albums.detail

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hamgar.soundvibe.core.common.formatDuration
import com.hamgar.soundvibe.core.designsystem.component.ArtworkImage
import com.hamgar.soundvibe.core.designsystem.component.ChevronLeft
import com.hamgar.soundvibe.core.designsystem.component.LocalMiniPlayerInset
import com.hamgar.soundvibe.core.designsystem.component.PlayPauseGlyph
import com.hamgar.soundvibe.core.designsystem.component.ShuffleGlyph
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.core.designsystem.theme.readableOn
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.model.SongArtwork
import com.hamgar.soundvibe.domain.model.artwork
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** The same page furniture as the crate page, so opening either reads as the same gesture. */
private val PageMargin = 22.dp
private val CoverSize = 186.dp
private val CoverRadius = 18.dp
private val ActionHeight = 48.dp
private val ActionRadius = 14.dp
private val TrackArtSize = 40.dp

/**
 * One album's tracks, opened from the Albums shelf.
 *
 * Built as the crate page's sibling — same sleeve, same figures, same action row — because they
 * are the same kind of object to a listener. Three things differ, all because an album is a
 * record rather than something the user assembled:
 *
 * - No ⋯ menu. There is nothing here to rename or delete: the album is a *reading* of the tags
 *   on the device, so the only honest way to change it is to edit a track's tags.
 * - No `+`. Tracks join an album by claiming to be on it, not by being added.
 * - Each row carries its own artist rather than the album name. On a compilation that is the
 *   only line on the row that varies, and on a normal album it costs nothing.
 */
@Composable
fun AlbumDetailScreen(
    albumId: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    // Keyed by the album for the same reason the crate page is: the view model store belongs to
    // the activity, so without the key a second album opened in one session would be handed the
    // first one's retained view model, and would show the first one's tracks.
    viewModel: AlbumDetailViewModel = koinViewModel(
        key = albumId,
        parameters = { parametersOf(albumId) },
    ),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    // The album's tracks can leave the device, or be retagged into some other album, while this
    // page is open — either way there is nothing left here to show.
    LaunchedEffect(uiState.isMissing) {
        if (uiState.isMissing) onBack()
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(contentPadding),
            // Room for the floating transport drawn over this list.
            contentPadding = PaddingValues(bottom = 24.dp + LocalMiniPlayerInset.current),
        ) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = PageMargin)
                        .padding(top = 14.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ChevronLeft(modifier = Modifier.clickable(onClick = onBack))
                }
            }

            item {
                AlbumHero(
                    cover = uiState.album?.cover,
                    title = uiState.title,
                    artist = uiState.artist,
                    trackCount = uiState.tracks.size,
                    totalDurationMs = uiState.totalDurationMs,
                )
            }

            item {
                ActionRow(
                    enabled = !uiState.isEmpty,
                    onPlayAll = viewModel::onPlayAll,
                    onShuffle = viewModel::onShuffle,
                )
            }

            item { Box(Modifier.height(20.dp)) }

            itemsIndexed(uiState.tracks, key = { _, song -> song.id }) { index, song ->
                TrackRow(
                    position = index + 1,
                    song = song,
                    isCurrent = song.id == uiState.currentSongId,
                    onClick = { viewModel.onTrackClick(index) },
                )
            }
        }
    }
}

@Composable
private fun AlbumHero(
    cover: SongArtwork?,
    title: String,
    artist: String,
    trackCount: Int,
    totalDurationMs: Long,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = PageMargin)
            .padding(top = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // No coloured stand-in as on the crate page: that one hashes the crate's id to keep the
        // tile and the page the same colour, and an album's key is its tags rather than an id
        // worth hashing. The striped placeholder ArtworkImage falls back to is the same one the
        // album tile showed, which is the continuity that matters here.
        ArtworkImage(model = cover, size = CoverSize, cornerRadius = CoverRadius)

        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge.copy(
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.24).sp,
            ),
            color = SoundvibeColors.TextPrimary,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 18.dp),
        )

        Text(
            text = artist,
            style = MaterialTheme.typography.bodyMedium,
            color = SoundvibeColors.TextSecondary,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp),
        )

        Row(
            modifier = Modifier.padding(top = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HeroFigure(trackCountLabel(trackCount))
            Box(
                modifier = Modifier
                    .size(3.dp)
                    .clip(CircleShape)
                    .background(SoundvibeColors.TextMuted),
            )
            HeroFigure(formatTotalDuration(totalDurationMs))
        }
    }
}

/** Wide-tracked mono, the app's voice for a measured quantity. */
@Composable
private fun HeroFigure(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 1.4.sp),
        color = SoundvibeColors.TextMuted,
    )
}

@Composable
private fun ActionRow(enabled: Boolean, onPlayAll: () -> Unit, onShuffle: () -> Unit) {
    val shape = RoundedCornerShape(ActionRadius)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = PageMargin)
            .padding(top = 22.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .height(ActionHeight)
                .clip(shape)
                .background(SoundvibeColors.Accent.copy(alpha = if (enabled) 1f else 0.35f))
                .clickable(enabled = enabled, onClick = onPlayAll),
            horizontalArrangement = Arrangement.spacedBy(9.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val label = readableOn(SoundvibeColors.Accent)
            PlayPauseGlyph(isPlaying = false, size = 15.dp, color = label)
            Text(
                text = "Play",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = label,
            )
        }

        Box(
            modifier = Modifier
                .size(ActionHeight)
                .clip(shape)
                .background(SoundvibeColors.Overlay.copy(alpha = 0.07f))
                .clickable(enabled = enabled, onClick = onShuffle),
            contentAlignment = Alignment.Center,
        ) {
            // The top-edge highlight the raised panels in Settings carry, which is what makes a
            // flat fill read as catching light rather than as a coloured rectangle.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .align(Alignment.TopCenter)
                    .background(SoundvibeColors.Overlay.copy(alpha = 0.08f)),
            )
            ShuffleGlyph(size = 19.dp, color = SoundvibeColors.TextPrimary)
        }
    }
}

@Composable
private fun TrackRow(position: Int, song: Song, isCurrent: Boolean, onClick: () -> Unit) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = PageMargin, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = position.toString(),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    letterSpacing = 0.sp,
                ),
                color = SoundvibeColors.TextMuted,
                // Fixed, so two-digit numbers do not shunt every title right of the ones above.
                modifier = Modifier.width(20.dp),
            )
            ArtworkImage(model = song.artwork, size = TrackArtSize, cornerRadius = 8.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    // The accent is the whole marker for the playing row — no icon, no bar.
                    color = if (isCurrent) SoundvibeColors.Accent else SoundvibeColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = song.artist,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = SoundvibeColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            Text(
                text = formatDuration(song.durationMs),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    letterSpacing = 0.sp,
                ),
                color = SoundvibeColors.TextMuted,
            )
        }
        Box(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = PageMargin)
                .height(1.dp)
                .background(SoundvibeColors.Overlay.copy(alpha = 0.05f)),
        )
    }
}

private fun trackCountLabel(count: Int): String =
    if (count == 1) "1 track" else "$count tracks"

/** As on the crate page: "48 min", or "1 hr 12 min" past the hour. */
private fun formatTotalDuration(durationMs: Long): String {
    val totalMinutes = durationMs / 60_000
    if (totalMinutes < 60) return "$totalMinutes min"
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return if (minutes == 0L) "$hours hr" else "$hours hr $minutes min"
}
