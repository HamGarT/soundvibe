package com.hamgar.soundvibe.feature.lyricseditor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hamgar.soundvibe.core.common.formatDuration
import com.hamgar.soundvibe.core.designsystem.component.CheckGlyph
import com.hamgar.soundvibe.core.designsystem.component.ClockGlyph
import com.hamgar.soundvibe.core.designsystem.component.CloseGlyph
import com.hamgar.soundvibe.core.designsystem.component.PlayPauseGlyph
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.core.designsystem.component.LocalFilmGrain
import com.hamgar.soundvibe.core.designsystem.component.filmGrainBehind
import com.hamgar.soundvibe.core.designsystem.theme.ambientGlowOverlay
import com.hamgar.soundvibe.domain.model.GlowLevel
import com.hamgar.soundvibe.domain.model.LyricLine
import com.hamgar.soundvibe.feature.nowplaying.component.DangerRed
import org.koin.compose.viewmodel.koinViewModel

private val PageMargin = 22.dp

/**
 * The lyrics editor.
 *
 * A full screen rather than a sheet over the player, because it owns the transport while it is
 * open — stamping a line means playing the track and tapping in time with it, which a sheet
 * covering the controls could not do.
 *
 * Two modes over the same document: Simple is the words, Synced is the timing. Switching
 * between them never converts anything — an untimed line simply shows no stamp — so the toggle
 * is free to move back and forth.
 */
@Composable
fun LyricsEditorScreen(
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    glowLevel: GlowLevel = GlowLevel.SOFT,
    /** Non-null when the user has set a background photograph — see [hasBackgroundImage]. */
    backgroundImagePath: String? = null,
    viewModel: LyricsEditorViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    // The image and its scrim are painted once at the app root. This screen's own gradient is
    // opaque and full-bleed, so it would cover them completely — the same problem Settings
    // has, and the same fix: with an image in force the page paints nothing and lets the root
    // through. The glow goes with it, since the two are never both on.
    val hasBackgroundImage = backgroundImagePath != null

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (hasBackgroundImage) {
                    Modifier
                } else {
                    Modifier
                        .background(
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    // Page rather than Ink: these follow a chosen background
                                    // colour, which Ink deliberately does not. See
                                    // SoundvibeColorScheme.page.
                                    0.0f to SoundvibeColors.PageElevated,
                                    0.6f to lerp(
                                        SoundvibeColors.PageElevated,
                                        SoundvibeColors.Page,
                                        0.7f,
                                    ),
                                    1.0f to SoundvibeColors.Page,
                                ),
                            ),
                        )
                        // Its own background hides the app-root wash, so the same one is laid
                        // back over it — see SettingsScreen, which has the identical problem.
                        .ambientGlowOverlay(glowLevel)
                        // The lifted page covers the app's backdrop, so in BACKDROP mode the
                        // texture has to be laid again here — under this screen's own content.
                        .filmGrainBehind(
                            enabled = LocalFilmGrain.current.onBackdrop,
                            strength = LocalFilmGrain.current.strength,
                        )
                },
            ),
    ) {
        // This screen edits text in its own body, so it resizes for the keyboard itself. It
        // used to get that from the Scaffold, whose insets included the IME — but that made
        // *every* screen compress when a keyboard appeared anywhere, and Now Playing has a
        // weighted column that visibly concertinaed. The inset now lives on the one screen
        // that needs it. See `App`.
        Column(modifier = Modifier.fillMaxSize().imePadding()) {
            EditorHeader(
                mode = uiState.mode,
                isSaved = uiState.isSaved,
                onClose = onClose,
                onModeSelected = viewModel::onModeSelected,
                onSave = viewModel::onSave,
            )

            Text(
                text = uiState.fileLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 1.0.sp),
                color = SoundvibeColors.Accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = PageMargin).padding(top = 8.dp),
            )

            when (uiState.mode) {
                LyricsEditorMode.SIMPLE -> SimpleMode(
                    uiState = uiState,
                    onLineChanged = viewModel::onLineChanged,
                    onAddTiming = { viewModel.onModeSelected(LyricsEditorMode.SYNCED) },
                    onClearAll = viewModel::onClearAll,
                    modifier = Modifier.weight(1f),
                )
                LyricsEditorMode.SYNCED -> SyncedMode(
                    uiState = uiState,
                    onStampLine = viewModel::onStampLine,
                    onRemoveLine = viewModel::onRemoveLine,
                    onAddLine = viewModel::onAddLineAtPosition,
                    onTogglePlayPause = viewModel::onTogglePlayPause,
                    onStampNext = viewModel::onStampNextLine,
                    onSeekTo = viewModel::onSeekTo,
                    onClearTimings = viewModel::onClearTimings,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/* ── Cabecera ─────────────────────────────────────────────────────────────── */
@Composable
private fun EditorHeader(
    mode: LyricsEditorMode,
    isSaved: Boolean,
    onClose: () -> Unit,
    onModeSelected: (LyricsEditorMode) -> Unit,
    onSave: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = PageMargin, end = PageMargin, top = 18.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(SoundvibeColors.Overlay.copy(alpha = 0.07f))
                .clickable(onClick = onClose),
            contentAlignment = Alignment.Center,
        ) {
            CloseGlyph(size = 17.dp)
        }

        Row(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(12.dp))
                .background(SoundvibeColors.Overlay.copy(alpha = 0.06f))
                .border(1.dp, SoundvibeColors.Overlay.copy(alpha = 0.09f), RoundedCornerShape(12.dp))
                .padding(3.dp),
        ) {
            LyricsEditorMode.entries.forEach { option ->
                val selected = option == mode
                Text(
                    text = option.name.lowercase().replaceFirstChar(Char::uppercase),
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp),
                    color = if (selected) SoundvibeColors.Accent else SoundvibeColors.TextSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(9.dp))
                        .background(
                            if (selected) SoundvibeColors.Accent.copy(alpha = 0.16f) else Color.Transparent,
                        )
                        .clickable { onModeSelected(option) }
                        .padding(vertical = 8.dp),
                )
            }
        }

        // Dimmed once there is nothing outstanding, so the tick reads as "unsaved work" rather
        // than as decoration.
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(
                    if (isSaved) SoundvibeColors.Overlay.copy(alpha = 0.07f) else SoundvibeColors.Accent,
                )
                .clickable(onClick = onSave),
            contentAlignment = Alignment.Center,
        ) {
            CheckGlyph(
                size = 17.dp,
                color = if (isSaved) SoundvibeColors.TextSecondary else SoundvibeColors.Ink,
            )
        }
    }
}

/* ── Modo simple ──────────────────────────────────────────────────────────── */
@Composable
private fun SimpleMode(
    uiState: LyricsEditorUiState,
    onLineChanged: (index: Int, text: String) -> Unit,
    onAddTiming: () -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = PageMargin, end = PageMargin, top = 16.dp),
        ) {
            item(key = "header") {
                Text(
                    text = "${uiState.lineCountLabel} · NO TIMING",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 1.6.sp),
                    color = SoundvibeColors.TextSecondary,
                    modifier = Modifier.padding(bottom = 14.dp),
                )
            }

            itemsIndexed(uiState.lines, key = { index, _ -> index }) { index, line ->
                SimpleLineRow(
                    number = index + 1,
                    text = line.text,
                    onTextChanged = { onLineChanged(index, it) },
                )
            }

            /*
             * The trailing row is how the document grows: typing into it appends rather than
             * replaces, so there is no separate "add line" affordance to hunt for.
             *
             * Its key has to be its own, and unlike any content row's.
             *
             * Without keys, a `LazyColumn` identifies items by position, and this row sits at
             * position 1 while the document is empty — exactly where content row 0 appears the
             * instant anything is pasted. Compose then treats the two as the same item and
             * hands the text field's live state, IME session and all, to a row now bound to
             * the first pasted line. The stale session settles by reporting the emptiness of
             * the field it *used* to be, which arrives as an edit clearing line 1: the pasted
             * lyrics show up with their opening line blanked out.
             */
            item(key = "trailing") {
                SimpleLineRow(
                    number = uiState.lines.size + 1,
                    text = "",
                    placeholder = "Type a line…",
                    onTextChanged = { onLineChanged(uiState.lines.size, it) },
                    modifier = Modifier.padding(bottom = 24.dp),
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(SoundvibeColors.Overlay.copy(alpha = 0.09f))
                .height(1.dp),
        ) {}

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = PageMargin)
                .padding(top = 14.dp, bottom = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(22.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val actionStyle = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, letterSpacing = 1.1.sp)
            // Inert: there is no lyrics provider to search. Present because the design's row
            // is three items wide.
            Text("SEARCH ONLINE", style = actionStyle, color = SoundvibeColors.Accent)
            // Took the slot the design gave "PASTE", which was inert and redundant besides —
            // pasting into a line already works through the field's own long-press menu, and
            // `onLineChanged` splits the newlines that arrive with it.
            ClearAction(
                label = "CLEAR ALL",
                enabled = uiState.hasLines,
                style = actionStyle,
                onConfirm = onClearAll,
            )
            Text(
                text = "ADD TIMING →",
                style = actionStyle,
                color = SoundvibeColors.TextSecondary,
                modifier = Modifier.weight(1f).clickable(onClick = onAddTiming),
                textAlign = TextAlign.End,
            )
        }
    }
}

@Composable
private fun SimpleLineRow(
    number: Int,
    text: String,
    onTextChanged: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = number.toString(),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, letterSpacing = 0.sp),
            color = SoundvibeColors.TextMuted,
            textAlign = TextAlign.End,
            modifier = Modifier.width(20.dp),
        )
        Box(modifier = Modifier.weight(1f)) {
            if (text.isEmpty() && placeholder != null) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp, lineHeight = 25.sp),
                    color = SoundvibeColors.TextMuted,
                )
            }
            BasicTextField(
                value = text,
                onValueChange = onTextChanged,
                textStyle = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 17.sp,
                    lineHeight = 25.sp,
                    color = SoundvibeColors.TextPrimary,
                ),
                cursorBrush = SolidColor(SoundvibeColors.Accent),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/* ── Modo sincronizado ────────────────────────────────────────────────────── */
@Composable
private fun SyncedMode(
    uiState: LyricsEditorUiState,
    onStampLine: (Int) -> Unit,
    onRemoveLine: (Int) -> Unit,
    onAddLine: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onStampNext: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onClearTimings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = PageMargin, vertical = 8.dp),
        ) {
            itemsIndexed(uiState.lines) { index, line ->
                SyncedLineRow(
                    line = line,
                    isNext = index == uiState.nextUnstampedIndex,
                    onStamp = { onStampLine(index) },
                    onRemove = { onRemoveLine(index) },
                )
            }
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onAddLine)
                        .padding(horizontal = 8.dp, vertical = 15.dp),
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "+",
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp),
                        color = SoundvibeColors.Accent,
                    )
                    Text(
                        text = "Add line at ${formatDuration(uiState.positionMs)}",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                        color = SoundvibeColors.TextSecondary,
                    )
                }
            }
        }

        StampPanel(
            uiState = uiState,
            onTogglePlayPause = onTogglePlayPause,
            onStampNext = onStampNext,
            onSeekTo = onSeekTo,
            onClearTimings = onClearTimings,
        )
    }
}

@Composable
private fun SyncedLineRow(
    line: LyricLine,
    isNext: Boolean,
    onStamp: () -> Unit,
    onRemove: () -> Unit,
) {
    val stamped = line.isTimed
    // The row waiting to be stamped is tinted, so the eye can find it without reading times.
    val stampColor = when {
        stamped -> SoundvibeColors.Accent
        isNext -> SoundvibeColors.TextPrimary
        else -> SoundvibeColors.TextMuted
    }

    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    if (isNext) SoundvibeColors.Overlay.copy(alpha = 0.05f) else Color.Transparent,
                )
                .padding(horizontal = 8.dp, vertical = 13.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (stamped) formatDuration(line.timestampMs) else "--:--",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 13.sp, letterSpacing = 0.sp),
                color = stampColor,
                modifier = Modifier.width(44.dp),
            )
            Text(
                text = line.text,
                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, lineHeight = 21.sp),
                color = if (stamped) SoundvibeColors.TextPrimary else SoundvibeColors.TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(SoundvibeColors.Overlay.copy(alpha = 0.07f))
                    .clickable(onClick = onStamp),
                contentAlignment = Alignment.Center,
            ) {
                ClockGlyph(size = 15.dp, color = stampColor)
            }
            Box(
                modifier = Modifier.size(22.dp).clickable(onClick = onRemove),
                contentAlignment = Alignment.Center,
            ) {
                CloseGlyph(size = 14.dp, color = SoundvibeColors.TextMuted)
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(SoundvibeColors.Overlay.copy(alpha = 0.07f)),
        )
    }
}

/** The dock: where you are, what is next, and the one button you keep tapping. */
@Composable
private fun StampPanel(
    uiState: LyricsEditorUiState,
    onTogglePlayPause: () -> Unit,
    onStampNext: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onClearTimings: () -> Unit,
) {
    Column {
        Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(SoundvibeColors.Overlay.copy(alpha = 0.09f)),
        )
        Column(modifier = Modifier.padding(horizontal = PageMargin).padding(top = 16.dp, bottom = 16.dp)) {
            // Replaced a "NOW AT 0:12" caption. The bar carries the same figure at its left
            // end, so the caption was saying twice what one control now says once — and this
            // one can be dragged.
            ScrubBar(
                positionMs = uiState.positionMs,
                durationMs = uiState.durationMs,
                onSeekTo = onSeekTo,
            )
            Text(
                text = uiState.nextUnstampedText,
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 21.sp, letterSpacing = (-0.4).sp),
                color = SoundvibeColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 8.dp),
            )

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(SoundvibeColors.Overlay.copy(alpha = 0.09f))
                        .clickable(onClick = onTogglePlayPause),
                    contentAlignment = Alignment.Center,
                ) {
                    PlayPauseGlyph(isPlaying = uiState.isPlaying, size = 16.dp)
                }
                Text(
                    text = "Stamp next line",
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                    color = SoundvibeColors.Ink,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(28.dp))
                        .background(SoundvibeColors.Accent)
                        .clickable(onClick = onStampNext)
                        .padding(vertical = 15.dp),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = "Play the track and tap Stamp to time each line as it comes.",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = SoundvibeColors.TextMuted,
                    modifier = Modifier.weight(1f),
                )
                ClearAction(
                    label = "CLEAR TIMINGS",
                    enabled = uiState.hasAnyTiming,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, letterSpacing = 1.1.sp),
                    onConfirm = onClearTimings,
                )
            }
        }
    }
}

/**
 * The scrub bar: where the track is, and the way to move it.
 *
 * Hand-drawn rather than a Material `Slider`, for the same reason the player's is — this one
 * is 4dp with a 12dp thumb, well inside what `SliderDefaults` will draw, and its ripple has no
 * place here. Deliberately a separate implementation from the player's: that one is fixed to
 * the transport's white-on-dark palette and its own margins, and parameterising it for two
 * callers would have meant reworking the screen this editor was opened from.
 *
 * Tap and drag both seek. Dragging is the one that matters in an editor — timing a line means
 * playing the same four seconds over and over.
 */
@Composable
private fun ScrubBar(positionMs: Long, durationMs: Long, onSeekTo: (Long) -> Unit) {
    val density = LocalDensity.current
    var trackWidthPx by remember { mutableIntStateOf(0) }
    val thumb = 12.dp

    val fraction = if (durationMs > 0L) {
        (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)
    } else {
        0f
    }
    val filled = with(density) { trackWidthPx.toDp() } * fraction

    fun seekToX(x: Float) {
        if (trackWidthPx <= 0 || durationMs <= 0L) return
        onSeekTo(((x / trackWidthPx).coerceIn(0f, 1f) * durationMs).toLong())
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                // Taller than the 4dp it draws: the touch target has to clear the 48dp-ish
                // minimum in at least one dimension, and a 4dp strip is unhittable.
                .height(20.dp)
                .onSizeChanged { trackWidthPx = it.width }
                .pointerInput(durationMs) {
                    detectTapGestures { offset -> seekToX(offset.x) }
                }
                .pointerInput(durationMs) {
                    detectHorizontalDragGestures { change, _ -> seekToX(change.position.x) }
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(SoundvibeColors.Overlay.copy(alpha = 0.12f)),
            )
            Box(
                modifier = Modifier
                    .width(filled)
                    .height(4.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(SoundvibeColors.Accent),
            )
            Box(
                // Pulled back by half its width so the thumb's *centre* tracks the position
                // and its body stays inside the bar at both ends.
                modifier = Modifier
                    .offset(x = filled - thumb / 2f)
                    .size(thumb)
                    .clip(CircleShape)
                    .background(SoundvibeColors.Accent),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            val style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 1.0.sp)
            Text(formatDuration(positionMs), style = style, color = SoundvibeColors.Accent)
            Text(formatDuration(durationMs), style = style, color = SoundvibeColors.TextMuted)
        }
    }
}

/**
 * A destructive text action that arms on the first tap and fires on the second.
 *
 * The same two-tap idiom as the delete rows elsewhere in the app, rather than a dialog: these
 * sit in a toolbar next to the thing they would empty, and a modal asking "are you sure" would
 * cover the very lines the user is deciding about. Disarms on its own, so a stray tap left
 * armed does not lie in wait.
 */
@Composable
private fun ClearAction(
    label: String,
    enabled: Boolean,
    style: TextStyle,
    onConfirm: () -> Unit,
) {
    var armed by remember { mutableStateOf(false) }

    LaunchedEffect(armed, enabled) {
        if (armed && enabled) {
            delay(ClearArmedTimeoutMillis)
            armed = false
        }
    }

    // Nothing to clear reads as inert rather than as a button that does nothing.
    if (!enabled) {
        Text(text = label, style = style, color = SoundvibeColors.TextMuted.copy(alpha = 0.4f))
        return
    }

    Text(
        text = if (armed) "TAP AGAIN" else label,
        style = style,
        color = if (armed) DangerRed else SoundvibeColors.TextSecondary,
        modifier = Modifier.clickable {
            if (armed) {
                onConfirm()
                armed = false
            } else {
                armed = true
            }
        },
    )
}

/** Long enough to move a thumb to the same spot twice, short enough that the armed state is
 *  gone by the time the user has looked away and come back. */
private const val ClearArmedTimeoutMillis = 3_000L
