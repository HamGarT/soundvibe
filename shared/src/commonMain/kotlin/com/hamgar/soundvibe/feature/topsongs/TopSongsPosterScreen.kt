package com.hamgar.soundvibe.feature.topsongs

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hamgar.soundvibe.core.designsystem.component.AnimatedShaderBackground
import com.hamgar.soundvibe.core.designsystem.component.ArtworkFill
import com.hamgar.soundvibe.core.designsystem.component.LocalMiniPlayerInset
import com.hamgar.soundvibe.core.designsystem.component.ScreenHeader
import com.hamgar.soundvibe.core.designsystem.component.placeholderArtworkColor
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.core.designsystem.theme.posterBodyFont
import com.hamgar.soundvibe.core.designsystem.theme.posterDisplayFont
import com.hamgar.soundvibe.domain.model.SongPlayStats
import com.hamgar.soundvibe.domain.model.artwork
import com.hamgar.soundvibe.feature.topsongs.component.TOP_SONG_SHADER
import org.koin.compose.viewmodel.koinViewModel

private val TopSongsScalePink = Color(0xFFF47E8C)
private val TopSongsScaleInk = Color(0xFF171315)
private val BackgroundInk = Color(0xFF14061F)

/** All numbers passed to u() are pixels measured on the 1095px wide design. */
private class TopSongsScale(val width: Dp) {
    fun u(px: Int): Dp = width * (px / 1095f)
}

@Composable
fun TopSongsPosterScreen(
    onBack: () -> Unit,
    onOpenFullRanking: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ListeningRecapViewModel = koinViewModel(),
) {
    val summary by viewModel.summary.collectAsStateWithLifecycle()
    val accent = SoundvibeColors.Accent
    Box(modifier.fillMaxSize().background(TopSongsScaleInk)) {

        val transition = rememberInfiniteTransition(label = "recap background")
        val phase by transition.animateFloat(
            initialValue = 0f,
            targetValue = 6.2831855f,
            animationSpec = infiniteRepeatable(tween(18000, easing = LinearEasing)),
            label = "recap phase",
        )
        AnimatedShaderBackground(
            shaderSource = TOP_SONG_SHADER,
            phase = { phase },
            fallback = SolidColor(BackgroundInk),
            modifier = Modifier.fillMaxSize(),
        )
        Column {
            ScreenHeader(title = "", onBack = onBack)
            BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                val p = TopSongsScale(min(maxWidth, 600.dp))
                // Space between song rows grows to use the free screen height.
                val free = maxHeight - 80.dp - LocalMiniPlayerInset.current
                val pitch = ((free.value / p.u(1).value - 590) / 4).toInt().coerceIn(216, 290)
                Column(Modifier.width(p.width).verticalScroll(rememberScrollState())) {
                    val songs = summary.ranked.take(5)
                    Box(Modifier.fillMaxWidth().height(p.u(590 + 4 * pitch))) {
                        p.TopSongsScaleText("My Top Songs", 45, Modifier.offset(x = p.u(78)).baselineAt(p.u(112)))
                        Canvas(Modifier.fillMaxSize()) { drawDecor(songs.size, pitch, accent) }
                        val first = songs.firstOrNull()
                        if (first == null) {
                            p.TopSongsScaleText("Play some music to see your top songs here.", 36,
                                Modifier.offset(p.u(78), p.u(200)).width(p.u(900)), posterBodyFont())
                        } else {
                            p.Hero(first, accent) { viewModel.onSongClick(first.song) }
                            songs.drop(1).forEachIndexed { i, stats ->
                                p.SongRow(i, pitch, stats) { viewModel.onSongClick(stats.song) }
                            }
                        }
                    }
                    Button(
                        onClick = onOpenFullRanking,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accent,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                    ) { Text("View all top songs") }
                    Spacer(Modifier.height(16.dp + LocalMiniPlayerInset.current))
                }
            }
        }
    }
}

@Composable
private fun TopSongsScale.TopSongsScaleText(
    text: String,
    size: Int,
    modifier: Modifier = Modifier,
    family: FontFamily = posterDisplayFont(),
    maxLines: Int = 2,
    stroke: Boolean = false,
) {
    // Sized from the poster width, so the layout doesn't break with large system fonts.
    val density = LocalDensity.current
    val fontSize = with(density) { u(size).toSp() }
    val strokeWidth = with(density) { u(2).toPx() }
    val accent = SoundvibeColors.Accent
    BasicText(
        text = text,
        modifier = modifier,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        style = TextStyle(
            color = accent, fontSize = fontSize, fontFamily = family,
            lineHeight = fontSize * 1.05f,
            drawStyle = if (stroke) Stroke(strokeWidth) else null,
        ),
    )
}

@Composable
private fun TopSongsScale.Hero(stats: SongPlayStats, accent: Color, onClick: () -> Unit) {
    TopSongsScaleText("#1", 140, Modifier.offset(x = u(128)).baselineAt(u(290)), stroke = true)
    Column(Modifier.offset(u(95), u(300)).width(u(370)).clickable(onClick = onClick)) {
        TopSongsScaleText(stats.song.title, 76)
        TopSongsScaleText(stats.song.artist, 44, Modifier.padding(start = u(6)), posterBodyFont())
    }

    // Orbit behind the cover, then the cover, then the front half of the orbit.
    Canvas(Modifier.fillMaxSize()) { drawOrbit(front = false, accent = accent) }
    Box(
        Modifier.offset(u(534), u(121)).size(u(397)).rotate(18f)
            .background(placeholderArtworkColor(stats.song.id))
            .border(u(2), accent)
            .clickable(onClick = onClick),
    ) {
        ArtworkFill(stats.song.artwork, placeholder = {}, modifier = Modifier.fillMaxSize())
    }
    Canvas(Modifier.fillMaxSize()) { drawOrbit(front = true, accent = accent) }
}

@Composable
private fun TopSongsScale.SongRow(index: Int, pitch: Int, stats: SongPlayStats, onClick: () -> Unit) {
    Box(Modifier.offset(y = u(590 + pitch * index)).fillMaxWidth().height(u(205)).clickable(onClick = onClick)) {
        TopSongsScaleText("0${index + 2}", 42, Modifier.offset(x = u(145)).baselineAt(u(117)))
        Box(
            Modifier.offset(x = u(253)).size(u(205))
                .background(placeholderArtworkColor(stats.song.id)),
        ) {
            ArtworkFill(stats.song.artwork, placeholder = {}, modifier = Modifier.fillMaxSize())
        }
        Column(
            Modifier.offset(x = u(500)).width(u(570)).fillMaxHeight(),
            verticalArrangement = Arrangement.Center,
        ) {
            TopSongsScaleText(stats.song.title, 43)
            TopSongsScaleText(stats.song.artist, 39, Modifier.padding(start = u(6)), posterBodyFont(), maxLines = 1)
        }
    }
}

/** Puts the first text baseline at y, which matches the design more exactly than top padding. */
private fun Modifier.baselineAt(y: Dp) = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    layout(placeable.width, placeable.height) {
        placeable.place(0, y.roundToPx() - placeable[FirstBaseline])
    }
}

private fun DrawScope.drawBackdrop() {
    val w = size.width
    val h = size.height
    drawRect(
        Brush.radialGradient(
            listOf(TopSongsScalePink, Color.Transparent), center = Offset.Zero, radius = w * 0.22f,
        ),
    )
    listOf(0.50f to 0.79f, 0.66f to 0.84f).forEach { (startX, endY) ->
        val wave = Path().apply {
            moveTo(w * startX, h)
            cubicTo(w * 0.80f, h * 0.94f, w * 0.82f, h * (endY + 0.02f), w, h * endY)
            lineTo(w, h)
            close()
        }
        drawPath(
            wave,
            Brush.linearGradient(
                listOf(Color.Transparent, TopSongsScalePink.copy(alpha = 0.45f)),
                start = Offset(w * 0.6f, h * 0.8f), end = Offset(w, h),
            ),
        )
    }
}

/** Sound wave icon and the numbered timeline. */
private fun DrawScope.drawDecor(songCount: Int, pitch: Int, accent: Color) {
    val s = size.width / 1095f
    listOf(961 to 8, 973 to 24, 984 to 14, 996 to 44, 1011 to 28, 1025 to 8).forEach { (x, len) ->
        drawLine(accent, Offset(x * s, (84 - len / 2) * s), Offset(x * s, (84 + len / 2) * s),
            strokeWidth = 5 * s, cap = StrokeCap.Round)
    }
    for (i in 0 until songCount - 1) {
        val center = 692 + pitch * i
        val from = if (i == 0) 565 else center - pitch + 36
        val to = center - 36
        drawLine(accent, Offset(178 * s, from * s), Offset(178 * s, to * s), strokeWidth = 2 * s)
        drawCircle(accent, 4 * s, Offset(178 * s, to * s))
        if (i < songCount - 2) drawCircle(accent, 4 * s, Offset(178 * s, (center + 36) * s))
    }
}

private fun DrawScope.drawOrbit(front: Boolean, accent: Color) {
    val s = size.width / 1095f
    val center = Offset(735 * s, 398 * s)
    rotate(degrees = -11f, pivot = center) {
        // Two passes: a soft wide glow, then the bright line.
        listOf(14f to 0.25f, 4f to 1f).forEach { (width, alpha) ->
            drawArc(
                color = accent.copy(alpha = alpha),
                startAngle = if (front) 0f else 180f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = center - Offset(300 * s, 102 * s),
                size = Size(600 * s, 204 * s),
                style = Stroke(width * s, cap = StrokeCap.Round),
            )
        }
    }
    if (front) {
        sparkle(Offset(515 * s, 505 * s), 24 * s, accent)
        sparkle(Offset(990 * s, 302 * s), 24 * s, accent)
    }
}

private fun DrawScope.sparkle(c: Offset, r: Float, accent: Color) {
    val star = Path().apply {
        moveTo(c.x, c.y - r)
        quadraticTo(c.x, c.y, c.x + r, c.y)
        quadraticTo(c.x, c.y, c.x, c.y + r)
        quadraticTo(c.x, c.y, c.x - r, c.y)
        quadraticTo(c.x, c.y, c.x, c.y - r)
        close()
    }
    drawPath(star, accent)
}
