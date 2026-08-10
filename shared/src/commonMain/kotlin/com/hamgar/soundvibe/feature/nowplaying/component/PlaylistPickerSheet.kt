package com.hamgar.soundvibe.feature.nowplaying.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hamgar.soundvibe.core.designsystem.component.CheckGlyph
import com.hamgar.soundvibe.core.designsystem.component.PlusGlyph
import com.hamgar.soundvibe.core.designsystem.component.placeholderArtworkColor
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.domain.model.Playlist
import com.hamgar.soundvibe.feature.queue.SheetTransitionMillis

private val SheetCorner = 22.dp

/** Roughly six rows before the list takes over the sheet. Past that it scrolls, so the
 *  "New playlist" row below stays reachable no matter how many crates exist. */
private val ListMaxHeight = 300.dp

private val CoverSize = 46.dp

/**
 * The crate picker behind "Add to playlist" in [MoreSheet].
 *
 * **Every tap commits immediately** — there is no OK/Cancel pair, and "DONE" only closes the
 * sheet. A checkbox list that batches its edits until a confirm button has to hold a pending
 * diff and reconcile it against a list that the repository can change underneath it; toggling
 * straight through means [checkedPlaylistIds] is always just what is stored, and the tick the
 * user sees is the truth rather than a promise.
 *
 * Naming a new playlist is a mode of this sheet rather than a second dialog: the design swaps
 * the "New playlist" row in place for a field and a CREATE button, which keeps the crates the
 * user is choosing between on screen while they name another one.
 */
@Composable
fun PlaylistPickerSheet(
    visible: Boolean,
    playlists: List<Playlist>,
    checkedPlaylistIds: Set<String>,
    onDismiss: () -> Unit,
    onTogglePlaylist: (playlistId: String) -> Unit,
    onCreatePlaylist: (name: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(SheetTransitionMillis)),
            exit = fadeOut(tween(SheetTransitionMillis)),
            modifier = Modifier.matchParentSize(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.6f))
                    .clickable(onClick = onDismiss),
            )
        }

        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically(tween(SheetTransitionMillis, easing = FastOutSlowInEasing)) { it },
            exit = slideOutVertically(tween(SheetTransitionMillis, easing = FastOutSlowInEasing)) { it },
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            var naming by remember { mutableStateOf(false) }
            var newName by remember { mutableStateOf("") }

            // Reset on close, so reopening never lands in the naming mode of a previous
            // session with a half-typed name still in the field.
            LaunchedEffect(visible) {
                if (!visible) {
                    naming = false
                    newName = ""
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .dropShadow(
                        shape = RoundedCornerShape(topStart = SheetCorner, topEnd = SheetCorner),
                        shadow = Shadow(
                            radius = 40.dp,
                            color = Color.Black,
                            offset = DpOffset(0.dp, (-18).dp),
                            alpha = 0.9f,
                        ),
                    )
                    .clip(RoundedCornerShape(topStart = SheetCorner, topEnd = SheetCorner))
                    .background(SoundvibeColors.Surface)
                    // Navigation bar normally; the keyboard once naming starts. `union` rather
                    // than a swap on `naming`, so the sheet is never briefly clear of neither
                    // during the IME animation.
                    .windowInsetsPadding(
                        WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)
                            .union(WindowInsets.ime),
                    )
                    .padding(start = 22.dp, end = 22.dp, top = 14.dp, bottom = 26.dp),
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(bottom = 16.dp)
                        .size(width = 44.dp, height = 4.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(SoundvibeColors.Overlay.copy(alpha = 0.18f)),
                )

                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Add to playlist",
                        style = MaterialTheme.typography.titleMedium,
                        color = SoundvibeColors.TextPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "DONE",
                        style = MaterialTheme.typography.labelMedium,
                        color = SoundvibeColors.TextSecondary,
                        modifier = Modifier.clickable(onClick = onDismiss),
                    )
                }
                Divider()

                // The only scrolling part of the sheet. The header, the new-playlist row and
                // the CREATE button all stay put — a scroll container around the whole sheet
                // would let the button the user is reaching for slide away under their thumb.
                LazyColumn(modifier = Modifier.heightIn(max = ListMaxHeight)) {
                    items(playlists, key = Playlist::id) { playlist ->
                        PlaylistRow(
                            playlist = playlist,
                            checked = playlist.id in checkedPlaylistIds,
                            onClick = { onTogglePlaylist(playlist.id) },
                        )
                    }
                }

                if (naming) {
                    NewPlaylistField(
                        name = newName,
                        onNameChange = { newName = it },
                        onCreate = {
                            val trimmed = newName.trim()
                            if (trimmed.isNotEmpty()) {
                                onCreatePlaylist(trimmed)
                                // Straight back to the row rather than staying open for a
                                // second name: the new crate appears in the list above
                                // already ticked, which is the thing worth seeing next.
                                naming = false
                                newName = ""
                            }
                        },
                    )
                } else {
                    NewPlaylistRow(onClick = { naming = true })
                }
            }
        }
    }
}

@Composable
private fun PlaylistRow(
    playlist: Playlist,
    checked: Boolean,
    onClick: () -> Unit,
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(vertical = 13.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(CoverSize)
                    .clip(RoundedCornerShape(10.dp))
                    .background(placeholderArtworkColor(playlist.id)),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = playlist.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = SoundvibeColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = trackCountLabel(playlist.trackCount),
                    style = MaterialTheme.typography.labelSmall,
                    color = SoundvibeColors.TextSecondary,
                    maxLines = 1,
                    modifier = Modifier.padding(top = 3.dp),
                )
            }
            CheckCircle(checked = checked)
        }
        Divider()
    }
}

/**
 * The tick target. Filled with the accent when on, so the state reads at a glance down a
 * list; an empty ring when off, rather than a greyed tick, which would look disabled.
 */
@Composable
private fun CheckCircle(checked: Boolean) {
    Box(
        modifier = Modifier
            .size(24.dp)
            .clip(CircleShape)
            .background(if (checked) SoundvibeColors.Accent else Color.Transparent)
            .border(
                width = 1.6.dp,
                color = if (checked) SoundvibeColors.Accent else SoundvibeColors.Overlay.copy(alpha = 0.28f),
                shape = CircleShape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (checked) CheckGlyph(size = 14.dp, color = SoundvibeColors.Ink)
    }
}

@Composable
private fun NewPlaylistRow(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(top = 16.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.size(CoverSize), contentAlignment = Alignment.Center) {
            DashedSquare()
            PlusGlyph()
        }
        Text(
            text = "New playlist",
            style = MaterialTheme.typography.titleSmall,
            color = SoundvibeColors.Accent,
        )
    }
}

/**
 * The dashed cover placeholder.
 *
 * Drawn rather than a `border`, because [androidx.compose.foundation.border] takes a solid
 * brush and has no dash option — the dashes are the whole point of the shape, marking the
 * slot as one that has no crate in it yet.
 */
@Composable
private fun DashedSquare() {
    val color = SoundvibeColors.Overlay.copy(alpha = 0.22f)
    Canvas(modifier = Modifier.size(CoverSize)) {
        val stroke = 1.4.dp.toPx()
        val radius = CornerRadius(10.dp.toPx())
        val dash = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))
        // Inset by half the stroke so the dashes sit inside the 46dp box rather than
        // straddling its edge, matching the solid covers they line up with.
        inset(stroke / 2f) {
            drawRoundRect(
                color = color,
                cornerRadius = radius,
                style = Stroke(width = stroke, pathEffect = dash),
            )
        }
    }
}

@Composable
private fun NewPlaylistField(
    name: String,
    onNameChange: (String) -> Unit,
    onCreate: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }

    // The row replaced a tap target, so the keyboard should already be up by the time the
    // field has finished appearing — otherwise the user taps "New playlist" and then has to
    // tap the field it turned into.
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    val canCreate = name.isNotBlank()

    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(12.dp))
                .background(SoundvibeColors.Overlay.copy(alpha = 0.06f))
                .border(
                    width = 1.dp,
                    color = SoundvibeColors.Overlay.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(12.dp),
                )
                .padding(horizontal = 14.dp, vertical = 13.dp),
        ) {
            if (name.isEmpty()) {
                Text(
                    text = "Playlist name",
                    style = MaterialTheme.typography.bodyLarge,
                    color = SoundvibeColors.TextMuted,
                )
            }
            BasicTextField(
                value = name,
                onValueChange = onNameChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = SoundvibeColors.TextPrimary),
                cursorBrush = SolidColor(SoundvibeColors.Accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onCreate() }),
                modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
            )
        }
        Text(
            text = "CREATE",
            style = MaterialTheme.typography.labelMedium,
            color = SoundvibeColors.Ink,
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(SoundvibeColors.Accent.copy(alpha = if (canCreate) 1f else 0.35f))
                .clickable(enabled = canCreate, onClick = onCreate)
                .padding(horizontal = 18.dp, vertical = 13.dp),
        )
    }
}

@Composable
private fun Divider() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(SoundvibeColors.Overlay.copy(alpha = 0.07f)),
    )
}

private fun trackCountLabel(count: Int): String =
    if (count == 1) "1 TRACK" else "$count TRACKS"
