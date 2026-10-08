package com.hamgar.soundvibe.feature.nowplaying.lyrics

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.util.lerp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.domain.model.LyricLine
import org.koin.compose.viewmodel.koinViewModel

/** The design's own gutter and rhythm. */
private val PageMargin = 32.dp
private val LineGap = 18.dp

/**
 * Colour changes ride the design's `transition: background 400ms ease`, stretched here so the
 * fade finishes with the size spring beside it rather than well before it.
 */
private const val HighlightMillis = 900

/**
 * Lyric type sizes, in sp, as plain floats so the active/inactive step can be animated.
 *
 * The line being sung is set larger as well as accented, which is what carries the highlight
 * when the tab is read at arm's length and the accent colour alone is too subtle to track.
 */
private const val LineFontSize = 17f
private const val ActiveLineFontSize = 22f

/** 24sp leading at the 17sp base, held proportional so the grown line keeps its rhythm. */
private const val LineHeightRatio = 24f / LineFontSize

/**
 * The inactive size as a fraction of the active one.
 *
 * Every line is laid out at [ActiveLineFontSize] and the inactive ones are *scaled down* to
 * this, rather than each being laid out at its own font size. Animating `fontSize` re-runs
 * text layout on every frame, so a line near the width of the pane would rewrap from one line
 * to two partway through the growth — a one-frame jump that no easing curve can smooth out.
 * Scaling never re-measures, so the wrap is decided once and holds.
 */
private const val InactiveLineScale = LineFontSize / ActiveLineFontSize

/**
 * How far back the lines that are not being sung are faded.
 *
 * On top of the colour step, not instead of it — the accent already separates the active line
 * by hue, and the fade separates it by weight, which is what survives being glanced at.
 */
private const val InactiveLineAlpha = 0.45f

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
            source = uiState.source,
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
    source: String? = null,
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
            // The catalogue's name rides along with the words it supplied — "LYRICS ·
            // LRCLIB" — and stands alone as before when the document is the user's own,
            // because there is then no service to name.
            Text(
                text = source?.let { "LYRICS · ${it.uppercase()}" } ?: "LYRICS",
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
        // Longer and flatter than the design's 400ms so it settles alongside the size spring;
        // at 400ms the colour arrived first and the growth trailed after it as a second event.
        animationSpec = tween(HighlightMillis, easing = LinearOutSlowInEasing),
        label = "lyric-line",
    )
    // A spring rather than a tween: `tween`'s default FastOutSlowIn leaves most of the travel
    // in the first few frames, which at this size step reads as a snap. A critically damped
    // spring puts the speed in the middle of the move and eases out long, so the line swells
    // instead of popping. No bounce — overshooting the size would be a visible wobble.
    // One 0..1 driver for both the size and the fade, rather than an animation each: derived
    // from a single value they cannot drift apart, however the spring is retuned later.
    val activation by animateFloatAsState(
        targetValue = if (isActive) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessVeryLow,
        ),
        label = "lyric-line-activation",
    )
    Text(
        text = line.text,
        // Always the active size; [InactiveLineScale] shrinks it back down. The slot each line
        // occupies is therefore constant, which is also what keeps the rest of the list still
        // while one line grows.
        style = MaterialTheme.typography.titleSmall.copy(
            fontSize = ActiveLineFontSize.sp,
            lineHeight = (ActiveLineFontSize * LineHeightRatio).sp,
        ),
        color = color,
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                val scale = lerp(InactiveLineScale, 1f, activation)
                scaleX = scale
                scaleY = scale
                alpha = lerp(InactiveLineAlpha, 1f, activation)
                // Anchored to the left edge, mid-height: scaling about the default centre
                // would slide the line rightwards as it shrank, away from the page margin
                // every other line is aligned to.
                transformOrigin = TransformOrigin(0f, 0.5f)
            }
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
