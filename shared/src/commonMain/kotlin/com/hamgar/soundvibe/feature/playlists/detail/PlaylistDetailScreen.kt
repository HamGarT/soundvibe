package com.hamgar.soundvibe.feature.playlists.detail

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.hamgar.soundvibe.core.designsystem.component.LocalMiniPlayerInset
import com.hamgar.soundvibe.core.designsystem.component.ArtworkImage
import com.hamgar.soundvibe.core.designsystem.component.ChevronLeft
import com.hamgar.soundvibe.core.designsystem.component.DialogTextField
import com.hamgar.soundvibe.core.designsystem.component.MoreGlyph
import com.hamgar.soundvibe.core.designsystem.component.PlayPauseGlyph
import com.hamgar.soundvibe.core.designsystem.component.PlusGlyph
import com.hamgar.soundvibe.core.designsystem.component.ShuffleGlyph
import com.hamgar.soundvibe.core.designsystem.component.SoundvibeDialog
import com.hamgar.soundvibe.core.designsystem.component.placeholderArtworkColor
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.core.designsystem.theme.readableOn
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.model.artwork
import com.hamgar.soundvibe.feature.nowplaying.component.DangerRed
import com.hamgar.soundvibe.feature.playlists.detail.component.CrateMenuSheet
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** The design's 22px gutter. Narrower than the 24dp this page used with a 42sp headline —
 *  the title is centred and half that size now, so the page can hold a tighter margin. */
private val PageMargin = 22.dp

/** The hero square. Fixed rather than a fraction of the width: it is a record sleeve, and one
 *  that grew with the screen would stop reading as an object of a known size. */
private val CoverSize = 186.dp

private val CoverRadius = 18.dp

/** Play, and the two icon buttons beside it. */
private val ActionHeight = 48.dp
private val ActionRadius = 14.dp

/** Cover art in a track row. Matches the mini player's thumbnail, which sits directly below
 *  this list — two different sizes stacked that close read as a mistake. */
private val TrackArtSize = 40.dp

/**
 * One crate, opened from the crates grid.
 *
 * Centred around a single square cover rather than led by a full-bleed headline: the crate is
 * presented as an object you opened, with its name under its sleeve, which is how the grid
 * tile that got you here is shaped too.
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
    /** Applied to the scrolling content only — see the note at the LazyColumn. */
    contentPadding: PaddingValues = PaddingValues(),
    /**
     * Raised while this screen has a sheet or dialog up.
     *
     * `Scaffold` draws its `bottomBar` after the content slot, so the app's mini player sits
     * *over* anything a screen renders — a sheet included, and no amount of ordering inside
     * the screen can change that. Rather than lift the modals into their own window, the app
     * takes the bar away while one is open. It is behind the sheet either way, and this keeps
     * it from showing at full brightness over a dimmed page.
     */
    onModalVisibleChange: (Boolean) -> Unit = {},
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

    val modalVisible = uiState.isMenuVisible || uiState.isRenaming ||
        uiState.isConfirmingDelete || uiState.pendingRemoval != null
    LaunchedEffect(modalVisible) { onModalVisibleChange(modalVisible) }
    // Leaving with a sheet open would otherwise strand the flag raised and cost the mini
    // player everywhere else.
    DisposableEffect(Unit) { onDispose { onModalVisibleChange(false) } }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            // The inset lands on the list, not on this screen, so the sheet and dialogs below
            // are free to reach the physical edges. Inset the whole screen instead and the
            // menu sheet stops short of the bottom, hovering above the mini player like a card
            // rather than sitting on the edge of the display.
            modifier = Modifier.fillMaxSize().padding(contentPadding),
            // Room for the floating transport drawn over this list.
            contentPadding = PaddingValues(bottom = 24.dp + LocalMiniPlayerInset.current),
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
                CrateHero(
                    playlistId = playlistId,
                    coverUri = uiState.playlist?.coverUri,
                    name = uiState.name,
                    trackCount = uiState.tracks.size,
                    totalDurationMs = uiState.totalDurationMs,
                )
            }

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
                item { Box(Modifier.height(20.dp)) }

                itemsIndexed(uiState.tracks, key = { _, song -> song.id }) { index, song ->
                    TrackRow(
                        position = index + 1,
                        song = song,
                        isCurrent = song.id == uiState.currentSongId,
                        onClick = { viewModel.onTrackClick(index) },
                        onLongClick = { viewModel.onTrackLongPress(song) },
                    )
                }
            }
        }

        CrateMenuSheet(
            visible = uiState.isMenuVisible,
            onDismiss = viewModel::onMenuDismiss,
            onRenameClick = viewModel::onRenameClick,
            onDeleteClick = viewModel::onDeleteClick,
        )

        RenameCrateDialog(
            visible = uiState.isRenaming,
            currentName = uiState.name,
            onConfirm = viewModel::onRenameConfirm,
            onDismiss = viewModel::onRenameDismiss,
        )

        SoundvibeDialog(
            visible = uiState.pendingRemoval != null,
            title = "Take \"${uiState.pendingRemoval?.title.orEmpty()}\" out?",
            confirmLabel = "Take out",
            confirmColor = DangerRed,
            onConfirm = viewModel::onRemoveConfirm,
            onDismiss = viewModel::onRemoveDismiss,
            content = {
                Text(
                    // The same reassurance the crate's own delete gives, for the same reason:
                    // red type over a list of songs reads as "this deletes the song".
                    text = "It leaves this crate. The file stays on your device.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SoundvibeColors.TextSecondary,
                )
            },
        )

        SoundvibeDialog(
            visible = uiState.isConfirmingDelete,
            title = "Delete \"${uiState.name}\"?",
            confirmLabel = "Delete",
            confirmColor = DangerRed,
            onConfirm = viewModel::onDeletePlaylist,
            onDismiss = viewModel::onDeleteDismiss,
            content = {
                Text(
                    // Says what is *not* going, which is the question a red "delete" over a
                    // list of songs raises.
                    text = if (uiState.tracks.size == 1) {
                        "The crate goes. Its 1 track stays on your device."
                    } else {
                        "The crate goes. Its ${uiState.tracks.size} tracks stay on your device."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = SoundvibeColors.TextSecondary,
                )
            },
        )
    }
}

/**
 * The rename dialog.
 *
 * The draft is seeded from the crate's current name and reset every time the dialog opens, so
 * cancelling and reopening never shows a half-edit from last time. Keyed on [currentName] as
 * well as [visible] — a rename from somewhere else while this is closed should be what the
 * field starts from next.
 */
@Composable
private fun RenameCrateDialog(
    visible: Boolean,
    currentName: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var draft by remember { mutableStateOf(currentName) }
    LaunchedEffect(visible, currentName) { if (visible) draft = currentName }

    val canSave = draft.isNotBlank() && draft.trim() != currentName

    SoundvibeDialog(
        visible = visible,
        title = "Rename playlist",
        confirmLabel = "Save",
        confirmEnabled = canSave,
        onConfirm = { onConfirm(draft) },
        onDismiss = onDismiss,
        content = {
            DialogTextField(
                value = draft,
                onValueChange = { draft = it },
                placeholder = "Playlist name",
                onSubmit = { if (canSave) onConfirm(draft) },
            )
        },
    )
}

/**
 * The sleeve, the name, and the two figures under it, centred as a column.
 *
 * The cover falls back to the crate's own tint rather than to the striped placeholder used for
 * track artwork: [placeholderArtworkColor] hashes the id, so the square here is the same
 * colour as the tile that was tapped to get here, and the transition reads as one object
 * opening rather than as two unrelated screens.
 */
@Composable
private fun CrateHero(
    playlistId: String,
    coverUri: String?,
    name: String,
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
        if (coverUri != null) {
            ArtworkImage(model = coverUri, size = CoverSize, cornerRadius = CoverRadius)
        } else {
            Box(
                modifier = Modifier
                    .size(CoverSize)
                    .clip(RoundedCornerShape(CoverRadius))
                    .background(placeholderArtworkColor(playlistId)),
            ) {
                // `inset 0 1px 0 rgba(255,255,255,.14)` — the same top-edge highlight the
                // raised panels in Settings carry, which is what makes a flat fill read as
                // catching light from above rather than as a coloured rectangle.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(SoundvibeColors.Overlay.copy(alpha = 0.14f)),
                )
            }
        }

        Text(
            text = name,
            style = MaterialTheme.typography.titleLarge.copy(
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.24).sp,
            ),
            color = SoundvibeColors.TextPrimary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 18.dp),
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

/**
 * Play all, shuffle, add — the same three actions as before, in the rounded-rectangle shapes
 * the rest of the design uses. Circles were the odd note here: nothing else on these pages is
 * one.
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
            // Ink on the accent, as everywhere the accent is used as a fill rather than as
            // type — see the period toggle on Top songs.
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

        SquareAction(enabled = enabled, onClick = onShuffle) {
            ShuffleGlyph(size = 19.dp, color = SoundvibeColors.TextPrimary)
        }
        SquareAction(enabled = true, onClick = onAddTracks) {
            PlusGlyph(size = 19.dp, color = SoundvibeColors.TextPrimary)
        }
    }
}

/**
 * A filled square rather than the outlined circle this row used to carry.
 *
 * `rgba(255,255,255,.07)` with a highlight along the top edge — the same treatment as the
 * raised panels in Settings, so the two buttons read as sitting on the page beside the accent
 * pill rather than as holes cut in it.
 */
@Composable
private fun SquareAction(
    enabled: Boolean,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(ActionRadius)
    Box(
        modifier = Modifier
            .size(ActionHeight)
            .clip(shape)
            .background(SoundvibeColors.Overlay.copy(alpha = 0.07f))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .align(Alignment.TopCenter)
                .background(SoundvibeColors.Overlay.copy(alpha = 0.08f)),
        )
        content()
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TrackRow(
    position: Int,
    song: Song,
    isCurrent: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(onClick = onClick, onLongClick = onLongClick)
                .padding(horizontal = PageMargin, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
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
            // Kept alongside the number rather than replacing it: the position is what a crate
            // is *for* — it has an order the user set — while the cover is what makes a track
            // findable by eye. ArtworkImage falls back to the app's striped placeholder when a
            // file carries no embedded art.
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
                    text = song.album,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = SoundvibeColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            Text(
                text = formatDuration(song.durationMs),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, letterSpacing = 0.sp),
                color = SoundvibeColors.TextMuted,
            )
        }
        Divider(alpha = 0.05f)
    }
}

/** Inset to the page margin, so the rule reads as separating the rows rather than as cutting
 *  the page in half. */
@Composable
private fun Divider(alpha: Float) {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = PageMargin)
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
