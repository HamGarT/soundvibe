package com.hamgar.soundvibe.feature.topsongs

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.min
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hamgar.soundvibe.core.designsystem.component.AnimatedShaderBackground
import com.hamgar.soundvibe.core.designsystem.component.ArtworkFill
import com.hamgar.soundvibe.core.designsystem.component.LocalMiniPlayerInset
import com.hamgar.soundvibe.core.designsystem.component.ScreenHeader
import com.hamgar.soundvibe.core.designsystem.component.placeholderArtworkColor
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.core.designsystem.theme.displayFamily
import com.hamgar.soundvibe.core.designsystem.theme.posterDisplayFont
import com.hamgar.soundvibe.domain.model.DisplayFont
import com.hamgar.soundvibe.domain.model.TopArtist
import com.hamgar.soundvibe.domain.model.SongArtwork
import com.hamgar.soundvibe.domain.model.artwork
import org.koin.compose.viewmodel.koinViewModel
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.center
import com.hamgar.soundvibe.feature.topsongs.component.TOP_SONG_SHADER
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

private val RecapPurple = Color(0xFFBA83E8)
private val RecapGreen = Color(0xFFA6E22E)

/** Darkens the background so text stays readable. 0 = off, higher = darker. */
private const val BackgroundDim = 0.5f
private val BackgroundInk = Color(0xFF000000)

private const val RecapYear = "2026"
private const val MinutesIn30Days = 30L * 24 * 60

/** Width of the card in the mockup. Every size below is in mockup pixels. */
private const val DesignWidth = 898f
private const val Margin = 67

private class Poster(
    private val unit: Dp,
    private val density: Density,
    val font: FontFamily,
    val headlineFont: FontFamily,
) {
    fun dp(px: Int): Dp = unit * px.toFloat()

    private fun sp(px: Int): TextUnit = with(density) { dp(px).toSp() }

    @Composable
    fun text(
        size: Int,
        line: Int,
        weight: FontWeight = FontWeight.Normal,
        color: Color = SoundvibeColors.TextPrimary,
        tracking: Float = 0f,
    ) = TextStyle(
        fontFamily = if (weight >= FontWeight.Bold) headlineFont else font,
        fontSize = sp(size),
        lineHeight = sp(line),
        fontWeight = weight,
        color = color,
        letterSpacing = tracking.em,
        lineHeightStyle = LineHeightStyle(
            alignment = LineHeightStyle.Alignment.Center,
            trim = LineHeightStyle.Trim.None,
        ),
    )
}

@Composable
fun ListeningRecapScreen(
    onBack: () -> Unit,
    onOpenTopSongs: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ListeningRecapViewModel = koinViewModel(),
) {
    val summary by viewModel.summary.collectAsStateWithLifecycle()
    val artistPhotos by viewModel.artistPhotos.collectAsStateWithLifecycle()
    val topArtists = remember(summary.ranked) {
        summary.ranked.groupBy { it.song.artist }
            .map { (name, tracks) ->
                val rankedTracks = tracks.sortedByDescending { it.playCount }
                TopArtist(
                    name = name,
                    artwork = rankedTracks.first().song.artwork,
                    playCount = tracks.sumOf { it.playCount },
                    songs = rankedTracks.map { it.song },
                )
            }
            .sortedByDescending { it.playCount }
            .take(3)
    }
    val display = displayFamily(DisplayFont.INTER)
    val headlineFont = posterDisplayFont()
    val density = LocalDensity.current

    val transition = rememberInfiniteTransition(label = "recap background")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 6.2831855f,
        animationSpec = infiniteRepeatable(tween(18000, easing = LinearEasing)),
        label = "recap phase",
    )

    Box(modifier = modifier.fillMaxSize()) {
        AnimatedShaderBackground(
            shaderSource = SIDE_GLOW_SHADER,
            phase = { phase },
            fallback = SolidColor(BackgroundInk),
            modifier = Modifier.fillMaxSize(),
        )
        Box(Modifier.fillMaxSize().background(BackgroundInk.copy(alpha = BackgroundDim)))

        Column(modifier = Modifier.fillMaxSize()) {
            ScreenHeader(title = "", onBack = onBack)
            BoxWithConstraints(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter,
            ) {
                // Scales with the screen width; capped so tablets don't get a giant poster.
                val width = min(maxWidth, 480.dp)
                val p = Poster(width / DesignWidth, density, display, headlineFont)

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Column(modifier = Modifier.width(width)) {
                        BrandBar(p)
                        Spacer(Modifier.height(p.dp(110)))
                        Hero(p)

                        Spacer(Modifier.height(p.dp(30)))
                        Text(
                            text = buildAnnotatedString {
                                append("Your ")
                                withStyle(SpanStyle(color = RecapPurple)) { append("Top Artists") }
                            },
                            style = p.text(56, 64, FontWeight.Black, tracking = -0.02f),
                            modifier = Modifier.padding(horizontal = p.dp(Margin)),
                        )
                        Spacer(Modifier.height(p.dp(14)))

                        if (topArtists.isEmpty()) {
                            Text(
                                text = "Play some music to see your top artists here.",
                                style = p.text(30, 40, color = SoundvibeColors.TextSecondary),
                                modifier = Modifier.padding(horizontal = p.dp(Margin), vertical = p.dp(24)),
                            )
                        } else {
                            topArtists.forEachIndexed { index, artist ->
                                RecapArtistRow(
                                    p = p,
                                    rank = index + 1,
                                    artist = artist,
                                    photoUrl = artistPhotos[artist.name],
                                    totalPlays = summary.totalPlays,
                                    onClick = { viewModel.onArtistClick(artist) },
                                )
                            }
                        }

                        Spacer(Modifier.height(p.dp(59)))
                        Minutes(p, minutes = summary.totalListeningMs / 60_000L)

                        Spacer(Modifier.height(p.dp(55)))
                        TextButton(
                            onClick = onOpenTopSongs,
                            modifier = Modifier.padding(start = p.dp(Margin)),
                        ) {
                            Text("Next: My Top Songs", color = RecapPurple)
                        }
                        Spacer(Modifier.height(p.dp(40) + LocalMiniPlayerInset.current))
                    }
                }
            }
        }
    }
}

@Composable
private fun BrandBar(p: Poster) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = p.dp(Margin), end = p.dp(Margin), top = p.dp(54)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(p.dp(6)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            listOf(20, 36, 54, 46, 20).forEach { barHeight ->
                Box(
                    Modifier
                        .size(width = p.dp(6), height = p.dp(barHeight))
                        .background(SoundvibeColors.TextPrimary, RoundedCornerShape(50)),
                )
            }
        }
        Spacer(Modifier.width(p.dp(20)))
        Text(
            text = "SoundVibe\nWrapped",
            style = p.text(26, 29, FontWeight.Bold),
            modifier = Modifier.weight(1f),
        )
        Text(
            text = RecapYear,
            style = p.text(34, 40, FontWeight.Bold),
            modifier = Modifier.align(Alignment.Top),
        )
    }
}

@Composable
private fun Hero(p: Poster) {
    Box(modifier = Modifier.fillMaxWidth()) {
        // Space for the headphones art. Put your Image in here (use fillMaxSize).
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(end = p.dp(Margin))
                .size(width = p.dp(300), height = p.dp(340)),
        )
        Column(modifier = Modifier.padding(horizontal = p.dp(Margin))) {
            Text(
                text = buildAnnotatedString {
                    append("Your month\nin ")
                    withStyle(SpanStyle(color = RecapPurple)) { append("music") }
                },
                style = p.text(100, 80, FontWeight.Black, tracking = -0.035f),
                softWrap = false,
            )
            Spacer(Modifier.height(p.dp(22)))
            Text(
                text = "A look at what played through your headphones over the last 30 days.",
                style = p.text(27, 32, color = SoundvibeColors.TextSecondary),
                modifier = Modifier.widthIn(max = p.dp(340)),
            )
        }
    }
}

@Composable
private fun RecapArtistRow(
    p: Poster,
    rank: Int,
    artist: TopArtist,
    photoUrl: String?,
    totalPlays: Int,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = p.dp(Margin), vertical = p.dp(8)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HeavyNumber(
            text = rank.toString(),
            style = p.text(66, 74, FontWeight.Black, color = RecapPurple),
            stroke = p.dp(4),
            modifier = Modifier.width(p.dp(68)),
        )
        Spacer(Modifier.width(p.dp(25)))
        ArtistPortrait(p, artist, photoUrl, totalPlays)
        Spacer(Modifier.width(p.dp(24)))
        Column(modifier = Modifier.weight(1f).padding(end = p.dp(16))) {
            Text(
                text = artist.name,
                style = p.text(32, 37, FontWeight.Bold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${artist.songs.size} ${if (artist.songs.size == 1) "song" else "songs"} played",
                style = p.text(26, 32),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            Modifier
                .size(width = 1.dp, height = p.dp(50))
                .background(SoundvibeColors.TextSecondary.copy(alpha = 0.5f)),
        )
        Column(
            modifier = Modifier.width(p.dp(145)),
            horizontalAlignment = Alignment.End,
        ) {
            Text(text = artist.playCount.toString(), style = p.text(27, 30, FontWeight.Bold))
            Text(text = "plays", style = p.text(23, 28))
        }
    }
}

private val FlowerShape = GenericShape { size, _ ->
    val outer = size.minDimension / 2f
    val valley = outer * 0.84f                    // lower = deeper notches
    val half = (PI / 8).toFloat()                 // 22.5°
    val d = (outer * outer - valley * valley) / (2f * (outer - valley * cos(half)))
    val petal = outer - d
    val sweep = atan2(valley * sin(half), valley * cos(half) - d) * 180f / PI.toFloat()

    repeat(8) { i ->
        val angle = i * 45f + 22.5f
        val rad = angle * PI.toFloat() / 180f
        val petalCenter = size.center + Offset(cos(rad), sin(rad)) * d
        arcTo(Rect(petalCenter, petal), angle - sweep, sweep * 2f, false)
    }
}
@Composable
private fun ArtistPortrait(p: Poster, artist: TopArtist, photoUrl: String?, totalPlays: Int) {
    val shape = RoundedCornerShape(
        topStart = p.dp(78), topEnd = p.dp(78),
        bottomEnd = p.dp(72), bottomStart = p.dp(72),
    )
    val fallback: @Composable () -> Unit = {
        ArtworkFill(artist.artwork, placeholder = {}, modifier = Modifier.fillMaxSize())
    }
    Box(modifier = Modifier.size(width = p.dp(170), height = p.dp(205))) {
        Box(
            Modifier.fillMaxSize().background(
                Brush.linearGradient(listOf(RecapPurple, Color(0xFFFF8B37))), shape,
            ).padding(p.dp(4)).clip(shape)
                .background(placeholderArtworkColor(artist.songs.first().id)),
        ) {
            if (photoUrl == null) fallback()
            else ArtworkFill(
                SongArtwork(songUri = photoUrl),
                placeholder = fallback,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Box(
            modifier = Modifier.align(Alignment.TopStart)
                .size(p.dp(61)).background(
                    Brush.linearGradient(listOf(Color(0xFFFF963E), RecapPurple)), FlowerShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text("TOP", style = p.text(22, 26, FontWeight.Black, color = Color(0xFF170D21)))
        }
        Box(
            modifier = Modifier.align(Alignment.BottomEnd)
                .size(width = p.dp(94), height = p.dp(57))
                .background(
                    Brush.linearGradient(listOf(RecapPurple, Color(0xFFFF963E))), CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            val percent = if (totalPlays > 0) artist.playCount * 100 / totalPlays else 0
            Text("$percent%", style = p.text(27, 30, FontWeight.Black, color = Color(0xFF170D21)))
        }
    }
}

@Composable
private fun Minutes(p: Poster, minutes: Long) {
    val percent = minutes * 100 / MinutesIn30Days
    val percentLabel = if (percent == 0L && minutes > 0) "<1%" else "$percent%"
    val captionStyle = p.text(28, 36)

    Column(modifier = Modifier.padding(horizontal = p.dp(Margin))) {
        Text(
            text = "Minutes\nlistened",
            style = p.text(50, 48, FontWeight.Black, tracking = -0.02f),
        )
        Spacer(Modifier.height(p.dp(4)))
        HeavyNumber(
            text = formatRecapNumber(minutes),
            style = p.text(124, 124, FontWeight.Black, color = RecapPurple),
            stroke = p.dp(6),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(p.dp(8))) {
            Text("That’s", style = captionStyle)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = percentLabel,
                    style = captionStyle.copy(color = RecapPurple, fontWeight = FontWeight.Bold),
                )
                Spacer(Modifier.height(p.dp(10)))
                Box(
                    Modifier
                        .size(width = p.dp(106), height = p.dp(6))
                        .background(RecapGreen, RoundedCornerShape(50)),
                )
            }
            Text("of the last 30 days.", style = captionStyle)
        }
    }
}

@Composable
private fun HeavyNumber(
    text: String,
    style: TextStyle,
    stroke: Dp,
    modifier: Modifier = Modifier,
) {
    val strokePx = with(LocalDensity.current) { stroke.toPx() }

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Text(text = text, style = style, maxLines = 1, softWrap = false)
        Text(
            text = text,
            style = style.copy(drawStyle = Stroke(width = strokePx, join = StrokeJoin.Round)),
            maxLines = 1,
            softWrap = false,
            // Visual copy only, so screen readers don't read the number twice.
            modifier = Modifier.clearAndSetSemantics {},
        )
    }
}

private fun formatRecapNumber(value: Long): String =
    value.toString().reversed().chunked(3).joinToString(",").reversed()
