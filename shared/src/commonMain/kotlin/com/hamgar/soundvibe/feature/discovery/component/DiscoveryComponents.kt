package com.hamgar.soundvibe.feature.discovery.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hamgar.soundvibe.core.designsystem.component.ArtworkImage
import com.hamgar.soundvibe.core.designsystem.component.SectionHeader
import com.hamgar.soundvibe.core.designsystem.component.placeholderArtworkColor
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.core.designsystem.theme.readableOn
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

private val TileHeight = 104.dp
private val CardSize = 132.dp

/**
 * The two colours a category wears, derived from its id rather than stored on the catalog.
 *
 * The accent sets the family and the tile's hashed tint pulls it toward the page, so a wall of
 * tiles reads as one palette while still telling categories apart. Deterministic in the id, so
 * a tile keeps the same colour across recompositions and launches.
 */
@Composable
fun categoryColors(id: String): Pair<Color, Color> {
    val accent = SoundvibeColors.Accent
    val tintA = placeholderArtworkColor(id)
    val tintB = placeholderArtworkColor("$id-tile")
    return lerp(accent, tintA, 0.35f) to lerp(accent, tintB, 0.62f)
}

/**
 * One tile of the "Genres" / "Moods & moments" grid.
 *
 * A gradient rather than an image: the app has no artwork for a genre, and inventing a cover
 * would be a made-up fact. The title and tagline are the whole content, so they are drawn in
 * whichever of ink or paper actually reads on the tile's colour.
 */
@Composable
fun CategoryTile(
    category: DiscoveryCategory,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val (start, end) = categoryColors(category.id)
    val content = readableOn(start)

    Column(
        modifier = modifier
            .height(TileHeight)
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.linearGradient(listOf(start, end)))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Spacer(Modifier.weight(1f))
        Text(
            text = category.title,
            style = MaterialTheme.typography.titleSmall.copy(
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
            ),
            color = content,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = category.tagline,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
            color = content.copy(alpha = 0.78f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 2.dp),
        )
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
