package com.hamgar.soundvibe.feature.discovery.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hamgar.soundvibe.core.designsystem.component.ArtworkImage
import com.hamgar.soundvibe.core.designsystem.component.SectionHeader
import com.hamgar.soundvibe.core.designsystem.component.filmGrain
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.domain.model.DiscoveryCategory
import com.hamgar.soundvibe.domain.model.SongArtwork

/** The page gutter shared by the discovery grid and a category page's shelves. */
internal val DiscoveryPageMargin = 22.dp

/**
 * The headline face for a discovery section title. The standard [SectionLabel] is the mono
 * caption voice; a discovery page's sections carry the page instead, so they wear the display
 * face and read as headlines.
 */
@Composable
internal fun discoverySectionTitleStyle(): TextStyle =
    MaterialTheme.typography.titleMedium.copy(letterSpacing = 0.5.sp)

private val CardSize = 132.dp

private val PetalShape = GenericShape { size, _ ->
    val w = size.width
    val h = size.height
    moveTo(w * 0.2f, 0f)
    lineTo(w * 0.76f, 0f)
    quadraticBezierTo(w, 0f, w, h * 0.24f)
    lineTo(w, h * 0.34f)
    quadraticBezierTo(w, h * 0.5f, w * 0.73f, h * 0.5f)
    quadraticBezierTo(w, h * 0.5f, w, h * 0.66f)
    lineTo(w, h * 0.76f)
    quadraticBezierTo(w, h, w * 0.76f, h)
    lineTo(w * 0.2f, h)
    quadraticBezierTo(0f, h, 0f, h * 0.8f)
    lineTo(0f, h * 0.2f)
    quadraticBezierTo(0f, 0f, w * 0.2f, 0f)
    close()
}

private val TwinShape = GenericShape { size, _ ->
    val w = size.width
    val h = size.height
    moveTo(w * 0.16f, 0f)
    lineTo(w * 0.39f, 0f)
    quadraticBezierTo(w * 0.5f, 0f, w * 0.5f, h * 0.12f)
    quadraticBezierTo(w * 0.5f, 0f, w * 0.61f, 0f)
    lineTo(w * 0.84f, 0f)
    quadraticBezierTo(w, 0f, w, h * 0.17f)
    lineTo(w, h * 0.34f)
    quadraticBezierTo(w, h * 0.5f, w * 0.89f, h * 0.5f)
    quadraticBezierTo(w, h * 0.5f, w, h * 0.66f)
    lineTo(w, h * 0.83f)
    quadraticBezierTo(w, h, w * 0.84f, h)
    lineTo(w * 0.61f, h)
    quadraticBezierTo(w * 0.5f, h, w * 0.5f, h * 0.88f)
    quadraticBezierTo(w * 0.5f, h, w * 0.39f, h)
    lineTo(w * 0.16f, h)
    quadraticBezierTo(0f, h, 0f, h * 0.83f)
    lineTo(0f, h * 0.64f)
    quadraticBezierTo(0f, h * 0.5f, w * 0.11f, h * 0.5f)
    quadraticBezierTo(0f, h * 0.5f, 0f, h * 0.36f)
    lineTo(0f, h * 0.17f)
    quadraticBezierTo(0f, 0f, w * 0.16f, 0f)
    close()
}

private data class CategoryPalette(
    val base: Color,
    val firstGlow: Color,
    val secondGlow: Color,
    val ink: Color,
)

private val CategoryPalettes = listOf(
    CategoryPalette(Color(0xFFFFC900), Color(0xFFFFE94B), Color(0xFFFF852B), Color.Black),
    CategoryPalette(Color(0xFF8756F6), Color(0xFFC991FF), Color(0xFF427BFF), Color.White),
    CategoryPalette(Color(0xFFFF4267), Color(0xFFFF8A4A), Color(0xFFFF50BD), Color.Black),
    CategoryPalette(Color(0xFF10CC91), Color(0xFF80F5A0), Color(0xFF00A8D4), Color.Black),
    CategoryPalette(Color(0xFF42B6FF), Color(0xFFB881FF), Color(0xFF5EF0E5), Color.Black),
    CategoryPalette(Color(0xFFFF7C23), Color(0xFFFFD948), Color(0xFFF55AC8), Color.Black),
    CategoryPalette(Color(0xFFDC7FFF), Color(0xFFFFA3C8), Color(0xFF86D6FF), Color.Black),
    CategoryPalette(Color(0xFFB8F47A), Color(0xFFFFEA81), Color(0xFF8EE7C6), Color.Black),
)

private fun categoryPalette(id: String): CategoryPalette =
    CategoryPalettes[(id.hashCode() and Int.MAX_VALUE) % CategoryPalettes.size]

@Composable
fun categoryColors(id: String): Pair<Color, Color> {
    val palette = categoryPalette(id)
    return palette.base to palette.firstGlow
}

@Composable
fun CategoryTile(
    category: DiscoveryCategory,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: Int = 0,
) {
    val palette = categoryPalette(category.id)
    val shape = when (variant) {
        1, 4 -> TwinShape
        3 -> CircleShape
        else -> PetalShape
    }
    val tileHeight = when (variant) {
        1 -> 226.dp
        3 -> 146.dp
        else -> 160.dp
    }

    Box(
        modifier = modifier
            .height(tileHeight)
            .clip(shape)
            .clickable(onClick = onClick),
    ) {
        Box(Modifier.fillMaxSize()
            .background(palette.base)
            .drawWithCache {
                val first = Brush.radialGradient(
                    listOf(palette.firstGlow, palette.firstGlow.copy(alpha = 0f)),
                    center = Offset(0f, 0f),
                    radius = size.width * 1.3f,
                )
                val second = Brush.radialGradient(
                    listOf(palette.secondGlow, palette.secondGlow.copy(alpha = 0f)),
                    center = Offset(size.width, size.height),
                    radius = size.width * 1.25f,
                )
                onDrawBehind {
                    drawRect(first)
                    drawRect(second)
                }
            }
            .filmGrain(enabled = true, strength = 65),
        )
        Text(
            text = category.title.take(2).uppercase(),
            style = MaterialTheme.typography.displayLarge.copy(fontSize = 76.sp, fontWeight = FontWeight.Black),
            color = palette.ink.copy(alpha = 0.15f),
            modifier = Modifier.align(Alignment.Center),
        )
        Column(modifier = Modifier.align(Alignment.BottomStart).padding(16.dp)) {
            Text(
                text = category.title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = palette.ink,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = category.tagline,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                color = palette.ink.copy(alpha = 0.7f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 3.dp),
            )
        }
    }
}

/**
 * A horizontal shelf of cards under a section label — the shape a category page is built from.
 *
 * [content] is a [LazyListScope], so the caller decides the items and their keys while the
 * shelf owns the label, the gutter and the spacing; every shelf on the page then lines up.
 */
@Composable
fun DiscoveryShelf(
    title: String,
    modifier: Modifier = Modifier,
    content: LazyListScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 22.dp, bottom = 8.dp),
    ) {
        SectionHeader(
            title = title,
            modifier = Modifier.padding(horizontal = DiscoveryPageMargin),
            // A step up from the standard section label: these carry the page, so they read as
            // headlines rather than the wide-tracked captions used inside a list.
            titleStyle = discoverySectionTitleStyle(),
        )
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp),
            contentPadding = PaddingValues(horizontal = DiscoveryPageMargin),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            content = content,
        )
    }
}

/**
 * One card on a discovery shelf: square or circular artwork with a title and a byline.
 *
 * [isCircle] matches an artist's avatar to the round crop YouTube Music gives it; [isCurrent]
 * is the only playing marker, the accent title, as everywhere else in the app.
 */
@Composable
fun MediaCard(
    title: String,
    subtitle: String,
    thumbUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isCircle: Boolean = false,
    isCurrent: Boolean = false,
) {
    Column(
        modifier = modifier
            .width(CardSize)
            .clickable(onClick = onClick),
    ) {
        ArtworkImage(
            model = thumbUrl?.let { SongArtwork(songUri = it) },
            size = CardSize,
            cornerRadius = if (isCircle) CardSize / 2 else 14.dp,
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = if (isCurrent) SoundvibeColors.Accent else SoundvibeColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 8.dp),
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
            color = SoundvibeColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}
