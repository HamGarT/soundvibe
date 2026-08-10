package com.hamgar.soundvibe.feature.playlists.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hamgar.soundvibe.core.common.formatDuration
import com.hamgar.soundvibe.core.designsystem.component.ChevronLeft
import com.hamgar.soundvibe.core.designsystem.component.MoreGlyph
import com.hamgar.soundvibe.core.designsystem.component.PlayPauseGlyph
import com.hamgar.soundvibe.core.designsystem.component.PlusGlyph
import com.hamgar.soundvibe.core.designsystem.component.ShuffleGlyph
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.feature.playlists.detail.component.CrateBanner
import com.hamgar.soundvibe.feature.playlists.detail.component.CrateMenuSheet
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** The design's 24px gutter — wider than the 22dp used on Songs, because this page is
 *  carrying a 42sp headline. */
private val PageMargin = 24.dp

/**
 * One crate, opened from the crates grid.
 *
 * The banner is deliberately the only full-bleed element: everything else holds [PageMargin],
 * which is what makes the strip read as a shelf the page is laid over.
 *
 * [onAddTracks] is **not wired to anything yet** — the design gives the `+` a place in the
 * action row, but choosing tracks to add needs a picker that has no design and no use case
 * behind it. It is a parameter so that wiring it later needs no change here, following the
 * same convention as [com.hamgar.soundvibe.feature.nowplaying.component.MoreSheet]'s stubs.
 */
@Composable
fun PlaylistDetailScreen(
    playlistId: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onAddTracks: () -> Unit = {},
    // Keyed by the crate, not just by type. The view model store belongs to the activity, so
    // without the key a second crate opened in the same session would be handed the first
    // one's retained view model — and would show the first one's tracks.
    viewModel: PlaylistDetailViewModel = koinViewModel(
        key = playlistId,
        parameters = { parametersOf(playlistId) },
    ),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    // Covers deletion from this screen's own menu *and* from anywhere else: either way the
    // crate is gone and there is nothing left here to show.
    LaunchedEffect(uiState.isMissing) {
        if (uiState.isMissing) onBack()
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            // Inside the list rather than pinned above it, as in the design: this page leads
            // with a headline, and a fixed bar over it would compete with that.
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp)
                        .padding(top = 14.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ChevronLeft(modifier = Modifier.clickable(onClick = onBack))
                    Box(modifier = Modifier.weight(1f))
                    MoreGlyph(
                        size = 22.dp,
                        color = SoundvibeColors.TextPrimary,
                        modifier = Modifier.clickable(onClick = viewModel::onMenuClick),
                    )
                }
            }

            item {
                CrateTitle(
                    name = uiState.name,
                    trackCount = uiState.tracks.size,
                    totalDurationMs = uiState.totalDurationMs,
                )
            }

            item { CrateBanner(modifier = Modifier.padding(top = 18.dp)) }

            item {
                ActionRow(
                    enabled = !uiState.isEmpty,
                    onPlayAll = viewModel::onPlayAll,
                    onShuffle = viewModel::onShuffle,
                    onAddTracks = onAddTracks,
                )
            }

            if (uiState.isEmpty) {
                item {
                    Text(
                        // Two different empty crates, and conflating them would be a lie in
                        // one direction or the other: a crate with no ids in it has never had
                        // anything added, while one whose ids resolve to nothing is holding
                        // tracks whose files are not on this device — deleted since, or (for
                        // the seeded sample crates) never real to begin with.
                        text = if (uiState.hasUnresolvedTracks) {
                            "None of this crate's tracks are on this device."
                        } else {
                            "Nothing in this crate yet. Add tracks from a song's ⋯ menu."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = SoundvibeColors.TextSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = PageMargin, vertical = 48.dp),
                    )
                }
            } else {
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

        CrateMenuSheet(
            visible = uiState.isMenuVisible,
            trackCount = uiState.tracks.size,
            onDismiss = viewModel::onMenuDismiss,
            onDeletePlaylist = viewModel::onDeletePlaylist,
        )
    }
}

@Composable
private fun CrateTitle(name: String, trackCount: Int, totalDurationMs: Long) {
    Column(modifier = Modifier.padding(horizontal = PageMargin).padding(top = 10.dp)) {
        Text(
            text = "PLAYLIST",
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.8.sp),
            color = SoundvibeColors.TextSecondary,
        )
        Text(
            // The one place in the app the display face runs this large. Tightened tracking
            // and a line height below 1.0 are what keep a two-line crate name reading as one
            // block rather than as two rows of text.
            text = name,
            style = MaterialTheme.typography.displaySmall.copy(
                fontSize = 42.sp,
                lineHeight = 41.sp,
                letterSpacing = (-1.5).sp,
            ),
            color = SoundvibeColors.TextPrimary,
            modifier = Modifier.padding(top = 8.dp),
        )
        Text(
            text = "${trackCountLabel(trackCount)} · ${formatTotalDuration(totalDurationMs)}",
            style = MaterialTheme.typography.bodySmall,
            color = SoundvibeColors.TextSecondary,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

/**
 * Play all, shuffle, add.
 *
 * [enabled] dims all three on an empty crate rather than hiding them: the row is what tells
 * the user what a crate is *for*, and it should still say that when there is nothing in one.
 */
@Composable
private fun ActionRow(
    enabled: Boolean,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onAddTracks: () -> Unit,
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = PageMargin, vertical = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .clip(CircleShape)
                    .background(SoundvibeColors.Accent.copy(alpha = if (enabled) 1f else 0.35f))
                    .clickable(enabled = enabled, onClick = onPlayAll),
                horizontalArrangement = Arrangement.spacedBy(9.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PlayPauseGlyph(isPlaying = false, size = 15.dp, color = SoundvibeColors.Ink)
                Text(
                    text = "Play all",
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                    color = SoundvibeColors.Ink,
                )
            }

            CircleAction(enabled = enabled, onClick = onShuffle) {
                ShuffleGlyph(size = 19.dp, color = SoundvibeColors.TextPrimary)
            }
            CircleAction(enabled = true, onClick = onAddTracks) {
                PlusGlyph(size = 19.dp, color = SoundvibeColors.TextPrimary)
            }
        }
        Divider(alpha = 0.09f)
    }
}

@Composable
private fun CircleAction(
    enabled: Boolean,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(50.dp)
            .clip(CircleShape)
            .border(1.dp, SoundvibeColors.Overlay.copy(alpha = 0.16f), CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun TrackRow(
    position: Int,
    song: Song,
    isCurrent: Boolean,
    onClick: () -> Unit,
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = PageMargin, vertical = 15.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = position.toString(),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, letterSpacing = 0.sp),
                color = SoundvibeColors.TextMuted,
                // Fixed, so two-digit numbers do not shunt every title right of the ones
                // above them.
                modifier = Modifier.width(20.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 16.sp),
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
                    modifier = Modifier.padding(top = 3.dp),
                )
            }
            Text(
                text = formatDuration(song.durationMs),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, letterSpacing = 0.sp),
                color = SoundvibeColors.TextMuted,
            )
        }
        Divider(alpha = 0.06f)
    }
}

@Composable
private fun Divider(alpha: Float) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(SoundvibeColors.Overlay.copy(alpha = alpha)),
    )
}

private fun trackCountLabel(count: Int): String =
    if (count == 1) "1 track" else "$count tracks"

/**
 * A crate's running time — "48 min", or "1 hr 12 min" past the hour.
 *
 * Not [formatDuration], which is the `m:ss` a *track* is measured in and would render a long
 * crate as "212:41". Not `formatListeningTime` either: "3.5H" is the stats screen's voice,
 * for figures being compared against each other rather than read as a length.
 */
private fun formatTotalDuration(durationMs: Long): String {
    val totalMinutes = durationMs / 60_000
    if (totalMinutes < 60) return "$totalMinutes min"
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return if (minutes == 0L) "$hours hr" else "$hours hr $minutes min"
}
