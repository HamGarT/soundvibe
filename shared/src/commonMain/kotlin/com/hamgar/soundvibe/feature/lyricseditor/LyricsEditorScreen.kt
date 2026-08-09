package com.hamgar.soundvibe.feature.lyricseditor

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hamgar.soundvibe.core.common.formatDuration
import com.hamgar.soundvibe.core.designsystem.component.CheckGlyph
import com.hamgar.soundvibe.core.designsystem.component.ClockGlyph
import com.hamgar.soundvibe.core.designsystem.component.CloseGlyph
import com.hamgar.soundvibe.core.designsystem.component.PlayPauseGlyph
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.core.designsystem.theme.ambientGlowOverlay
import com.hamgar.soundvibe.domain.model.GlowLevel
import com.hamgar.soundvibe.domain.model.LyricLine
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
    viewModel: LyricsEditorViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to SoundvibeColors.InkElevated,
                        0.6f to lerp(SoundvibeColors.InkElevated, SoundvibeColors.Ink, 0.7f),
                        1.0f to SoundvibeColors.Ink,
                    ),
                ),
            )
            // Its own background hides the app-root wash, so the same one is laid back over
            // it — see SettingsScreen, which has the identical problem.
            .ambientGlowOverlay(glowLevel),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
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
                    modifier = Modifier.weight(1f),
                )
                LyricsEditorMode.SYNCED -> SyncedMode(
                    uiState = uiState,
                    onStampLine = viewModel::onStampLine,
                    onRemoveLine = viewModel::onRemoveLine,
                    onAddLine = viewModel::onAddLineAtPosition,
                    onTogglePlayPause = viewModel::onTogglePlayPause,
                    onStampNext = viewModel::onStampNextLine,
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
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = PageMargin, end = PageMargin, top = 16.dp),
        ) {
            item {
                Text(
                    text = "${uiState.lineCountLabel} · NO TIMING",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 1.6.sp),
                    color = SoundvibeColors.TextSecondary,
                    modifier = Modifier.padding(bottom = 14.dp),
                )
            }

            itemsIndexed(uiState.lines) { index, line ->
                SimpleLineRow(
                    number = index + 1,
                    text = line.text,
                    onTextChanged = { onLineChanged(index, it) },
                )
            }

            // The trailing row is how the document grows: typing into it appends rather than
            // replaces, so there is no separate "add line" affordance to hunt for.
            item {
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
            // Both are inert: there is no lyrics provider to search and no clipboard read in
            // commonMain. Present because the design's row is three items wide.
            Text("SEARCH ONLINE", style = actionStyle, color = SoundvibeColors.Accent)
            Text("PASTE", style = actionStyle, color = SoundvibeColors.TextSecondary)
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
) {
    Column {
        Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(SoundvibeColors.Overlay.copy(alpha = 0.09f)),
        )
        Column(modifier = Modifier.padding(horizontal = PageMargin).padding(top = 16.dp, bottom = 16.dp)) {
            Text(
                text = "NOW AT ${formatDuration(uiState.positionMs)}",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 1.6.sp),
                color = SoundvibeColors.TextSecondary,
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

            Text(
                text = "Play the track and tap Stamp to time each line as it comes.",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = SoundvibeColors.TextMuted,
                modifier = Modifier.padding(top = 11.dp),
            )
        }
    }
}
