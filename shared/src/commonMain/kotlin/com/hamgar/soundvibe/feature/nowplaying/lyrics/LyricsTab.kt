package com.hamgar.soundvibe.feature.nowplaying.lyrics

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.domain.model.LyricLine
import org.koin.compose.viewmodel.koinViewModel

/** The design's own gutter and rhythm. */
private val PageMargin = 32.dp
private val LineGap = 18.dp

/** Colour changes ride the design's `transition: background 400ms ease`. */
private const val HighlightMillis = 400

/**
 * Placeholder line shapes, as fractions of the available width.
 *
 * Uneven on purpose — a stack of equal bars reads as a loading skeleton, whereas ragged
 * right-hand edges read as verses. The last of each pair is short, which is roughly how sung
 * lines fall.
 */
private val PlaceholderLineWidths = listOf(0.88f, 0.62f, 0.80f, 0.45f, 0.84f, 0.55f)

private val PlaceholderLineHeight = 12.dp

/**
 * The Lyrics tab.
 *
 * Two quite different layouts behind one entry point. With no lyrics stored the design's
 * placeholder is a fixed handful of bars that should sit centred in the pane; with real
 * lyrics it is an arbitrarily long list that has to follow the track. Those want different
 * containers, so they get them.
 */
@Composable
fun LyricsTab(
    modifier: Modifier = Modifier,
    onEditLyrics: () -> Unit = {},
    viewModel: LyricsViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    if (uiState.lines.isEmpty()) {
        PlaceholderLyrics(
            progress = uiState.progress,
            onEditLyrics = onEditLyrics,
            modifier = modifier,
        )
    } else {
        TimedLyrics(
            lines = uiState.lines,
            activeLineIndex = uiState.activeLineIndex,
            onLineClick = viewModel::onLineClick,
            onEditLyrics = onEditLyrics,
            modifier = modifier,
        )
    }
}

/* ── Letras reales ────────────────────────────────────────────────────────── */

/** Index of the header, which every line sits after — the offset the scroll has to account
 *  for when it targets a line by index. */
private const val HeaderItems = 1

@Composable
private fun TimedLyrics(
    lines: List<LyricLine>,
    activeLineIndex: Int,
    onLineClick: (Int) -> Unit,
    onEditLyrics: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()

    // Follows the track. Keyed on the index alone, so it fires once when the line changes
    // rather than on every position tick — the player reports a new position twice a second
    // and re-launching this that often would restart the animation before it ever arrived.
    LaunchedEffect(activeLineIndex) {
        if (activeLineIndex < 0) return@LaunchedEffect

        val target = activeLineIndex + HeaderItems
        val layout = listState.layoutInfo
        val lineHeight = layout.visibleItemsInfo.firstOrNull { it.index == target }?.size ?: 0

        // A negative offset pushes the item down from the top of the viewport. Half the
        // viewport less half the line lands it in the middle, which keeps the lines already
        // sung visible above and the ones coming below.
        listState.animateScrollToItem(
            index = target,
            scrollOffset = -((layout.viewportSize.height - lineHeight) / 2),
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(horizontal = PageMargin, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(LineGap),
    ) {
        item {
            Text(
                text = "LYRICS",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 1.4.sp),
                color = SoundvibeColors.TextSecondary,
            )
        }

        itemsIndexed(lines) { index, line ->
            LyricLineText(
                line = line,
                isActive = index == activeLineIndex,
                onClick = { onLineClick(index) },
            )
        }

        item {
            EditLyricsButton(onClick = onEditLyrics, modifier = Modifier.padding(top = 6.dp, bottom = 16.dp))
        }
    }
}

/**
 * One lyric line.
 *
 * Tapping seeks the track to the line's own timestamp — the fastest way to replay a phrase.
 * Only timed lines are clickable: an untimed one has nowhere to seek to, and offering the
 * gesture anyway would just look broken.
 */
@Composable
private fun LyricLineText(
    line: LyricLine,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val color by animateColorAsState(
        targetValue = when {
            isActive -> SoundvibeColors.Accent
            line.isTimed -> SoundvibeColors.TextSecondary
            // Dimmer again, so a line with no timing is visibly not part of the sync.
            else -> SoundvibeColors.TextMuted
        },
        animationSpec = tween(HighlightMillis),
        label = "lyric-line",
    )
    Text(
        text = line.text,
        style = MaterialTheme.typography.titleSmall.copy(fontSize = 17.sp, lineHeight = 24.sp),
        color = color,
        modifier = modifier
            .fillMaxWidth()
            .then(if (line.isTimed) Modifier.clickable(onClick = onClick) else Modifier),
    )
}

/* ── Marcador de posición ─────────────────────────────────────────────────── */

@Composable
private fun PlaceholderLyrics(
    progress: Float,
    onEditLyrics: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // BoxWithConstraints so the column can be told to be *at least* as tall as the viewport.
    // Inside a scroll container a Column is otherwise only as tall as its content, which
    // leaves `Alignment.CenterVertically` nothing to centre within — so the bars would sit at
    // the top instead of in the middle. With the minimum in place it centres while it fits
    // and scrolls once it does not.
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val viewportHeight = maxHeight

        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .heightIn(min = viewportHeight)
                .padding(horizontal = PageMargin)
                .padding(top = 6.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(LineGap, Alignment.CenterVertically),
        ) {
            Text(
                text = "LYRICS · PLACEHOLDER",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 1.4.sp),
                color = SoundvibeColors.TextSecondary,
            )

            // Stepped through in proportion to the track — see LyricsUiState.progress.
            val activeIndex = (progress * PlaceholderLineWidths.size)
                .toInt()
                .coerceIn(0, PlaceholderLineWidths.lastIndex)

            PlaceholderLineWidths.forEachIndexed { index, widthFraction ->
                PlaceholderLine(widthFraction = widthFraction, isActive = index == activeIndex)
            }

            EditLyricsButton(onClick = onEditLyrics, modifier = Modifier.padding(top = 6.dp))
        }
    }
}

@Composable
private fun PlaceholderLine(
    widthFraction: Float,
    isActive: Boolean,
    modifier: Modifier = Modifier,
) {
    val color by animateColorAsState(
        targetValue = if (isActive) {
            SoundvibeColors.Accent
        } else {
            SoundvibeColors.Overlay.copy(alpha = 0.10f)
        },
        animationSpec = tween(HighlightMillis),
        label = "lyric-placeholder-line",
    )
    Box(
        modifier = modifier
            .fillMaxWidth(widthFraction)
            .height(PlaceholderLineHeight)
            .clip(RoundedCornerShape(4.dp))
            .background(color),
    )
}

/**
 * Sized to its label and left-aligned rather than stretched, matching the design's
 * `align-self: flex-start` — a full-width button would read as the tab's primary action, and
 * this is a footnote to it.
 */
@Composable
private fun EditLyricsButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier = modifier) {
        Text(
            text = "EDIT LYRICS",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 1.2.sp),
            color = SoundvibeColors.Accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .border(1.dp, SoundvibeColors.Overlay.copy(alpha = 0.18f), RoundedCornerShape(20.dp))
                .clickable(onClick = onClick)
                .padding(horizontal = 14.dp, vertical = 8.dp),
        )
    }
}
