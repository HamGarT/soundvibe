package com.hamgar.soundvibe.feature.home.component

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hamgar.soundvibe.core.designsystem.component.ArtworkFill
import com.hamgar.soundvibe.core.designsystem.component.filmGrain
import com.hamgar.soundvibe.core.designsystem.component.placeholderArtworkColor
import com.hamgar.soundvibe.domain.model.Playlist
import com.hamgar.soundvibe.domain.model.SongArtwork

/** The same vivid color combinations and soft glows used by Search's category tiles. */
private data class FolderPalette(
    val base: Color,
    val firstGlow: Color,
    val secondGlow: Color,
    val ink: Color,
)

private val FolderPalettes = listOf(
    FolderPalette(Color(0xFFFFC900), Color(0xFFFFE94B), Color(0xFFFF852B), Color.Black),
    FolderPalette(Color(0xFF8756F6), Color(0xFFC991FF), Color(0xFF427BFF), Color.White),
    FolderPalette(Color(0xFFFF4267), Color(0xFFFF8A4A), Color(0xFFFF50BD), Color.Black),
    FolderPalette(Color(0xFF10CC91), Color(0xFF80F5A0), Color(0xFF00A8D4), Color.Black),
    FolderPalette(Color(0xFF42B6FF), Color(0xFFB881FF), Color(0xFF5EF0E5), Color.Black),
    FolderPalette(Color(0xFFFF7C23), Color(0xFFFFD948), Color(0xFFF55AC8), Color.Black),
    FolderPalette(Color(0xFFDC7FFF), Color(0xFFFFA3C8), Color(0xFF86D6FF), Color.Black),
    FolderPalette(Color(0xFFB8F47A), Color(0xFFFFEA81), Color(0xFF8EE7C6), Color.Black),
)

/** Position and tilt of each cover peeking out of the folder. */
private data class CoverSlot(val x: Int, val y: Int, val angle: Float)

private val CoverSlots = listOf(
    CoverSlot(x = 18, y = 14, angle = -10f),
    CoverSlot(x = 59, y = 5, angle = 2f),
    CoverSlot(x = 99, y = 13, angle = 12f),
)

private val CardWidth = 166.dp
private val CardHeight = 141.dp
private val FlapHeight = 90.dp

/** How soft the covers look through the front flap. */
private val FrostRadius = 10.dp

@Composable
fun CratesRow(
    crates: List<Playlist>,
    artwork: Map<String, List<SongArtwork>>,
    onCrateClick: (Playlist) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Sorting IDs keeps the visible folders distinct when their track counts reorder them.
    val palettesById = crates.map { it.id }.distinct().sorted()
        .mapIndexed { index, id -> id to FolderPalettes[index % FolderPalettes.size] }
        .toMap()

    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        itemsIndexed(crates, key = { _, crate -> crate.id }) { _, crate ->
            CrateCard(
                crate = crate,
                artwork = artwork[crate.id].orEmpty(),
                palette = palettesById.getValue(crate.id),
                onClick = { onCrateClick(crate) },
            )
        }
    }
}

@Composable
private fun CrateCard(
    crate: Playlist,
    artwork: List<SongArtwork>,
    palette: FolderPalette,
    onClick: () -> Unit,
) {
    val contentColor = palette.ink

    Box(
        modifier = Modifier
            .size(width = CardWidth, height = CardHeight)
            .clip(RoundedCornerShape(11.dp))
            .clickable(onClick = onClick),
    ) {
        // Sharp back and covers
        FolderContents(crate, artwork, palette, Modifier.fillMaxSize())

        // Frosted front flap, tab on the right
        FrostedFlap(
            crate = crate,
            artwork = artwork,
            palette = palette,
            modifier = Modifier.align(Alignment.BottomCenter),
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 12.dp, end = 44.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            Text(
                text = crate.name,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = 15.sp,
                    lineHeight = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (crate.trackCount == 1) "1 track" else "${crate.trackCount} tracks",
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp, lineHeight = 14.sp),
                color = contentColor.copy(alpha = 0.7f),
            )
        }

        // Round badge, uses the first cover
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 10.dp, bottom = 12.dp)
                .size(28.dp)
                .clip(CircleShape)
                .background(placeholderArtworkColor(crate.id)),
        ) {
            artwork.firstOrNull()?.let { cover ->
                ArtworkFill(cover, placeholder = {}, modifier = Modifier.fillMaxSize())
            }
        }
    }
}

/** Everything behind the front flap: the back of the folder and the covers. */
@Composable
private fun FolderContents(
    crate: Playlist,
    artwork: List<SongArtwork>,
    palette: FolderPalette,
    modifier: Modifier = Modifier,
) {
    val coverCount = crate.trackCount.coerceIn(0, CoverSlots.size)

    Box(modifier = modifier) {
        // Back of the folder, tab on the left
        Box(
            modifier = Modifier
                .padding(top = 22.dp)
                .fillMaxSize()
                .clip(FolderShape(tabOnLeft = true))
                .background(lerp(palette.base, Color.Black, 0.18f)),
        )

        CoverSlots.take(coverCount).forEachIndexed { index, slot ->
            Cover(
                artwork = artwork.getOrNull(index),
                placeholder = placeholderArtworkColor("${crate.id}:$index"),
                folded = index == coverCount - 1,
                modifier = Modifier
                    .offset(x = slot.x.dp, y = slot.y.dp)
                    .size(width = 51.dp, height = 70.dp)
                    .rotate(slot.angle),
            )
        }
    }
}

/**
 * Frosted glass is three layers: a blurred copy of what is behind the flap,
 * a see-through tint, and a light rim along the edge.
 */
@Composable
private fun FrostedFlap(
    crate: Playlist,
    artwork: List<SongArtwork>,
    palette: FolderPalette,
    modifier: Modifier = Modifier,
) {
    val shape = FolderShape(tabOnLeft = false)
    // Modifier.blur does nothing below Android 12, so those devices get a more solid tint.
    val canBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(FlapHeight)
            .clip(shape),
    ) {
        if (canBlur) {
            FolderContents(
                crate = crate,
                artwork = artwork,
                palette = palette,
                modifier = Modifier
                    .fillMaxWidth()
                    // Full card height, bottom aligned, so the copy lines up with the original.
                    .wrapContentHeight(align = Alignment.Bottom, unbounded = true)
                    .height(CardHeight)
                    .blur(FrostRadius)
                    .clearAndSetSemantics {},
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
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
                    val rim = Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.7f), Color.White.copy(alpha = 0.12f)),
                    )
                    val outline = shape.createOutline(size, layoutDirection, this)
                    // Half of the stroke is clipped away, leaving a 1dp edge.
                    val stroke = Stroke(width = 2.dp.toPx())

                    onDrawBehind {
                        drawRect(palette.base, alpha = if (canBlur) 0.45f else 0.82f)
                        drawRect(first, alpha = 0.4f)
                        drawRect(second, alpha = 0.4f)
                        drawRect(Color.White, alpha = 0.08f)
                        drawOutline(outline, brush = rim, style = stroke)
                    }
                }
                .filmGrain(enabled = true, strength = 65),
        )
    }
}

@Composable
private fun Cover(
    artwork: SongArtwork?,
    placeholder: Color,
    folded: Boolean,
    modifier: Modifier = Modifier,
) {
    val shape = if (folded) CutCornerShape(topEnd = 15.dp) else RoundedCornerShape(6.dp)

    Box(modifier = modifier.shadow(4.dp, shape).background(placeholder)) {
        artwork?.let { cover ->
            ArtworkFill(cover, placeholder = {}, modifier = Modifier.fillMaxSize())
        }
        if (folded) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(15.dp)
                    .clip(FoldShape)
                    .background(lerp(placeholder, Color.White, 0.6f)),
            )
        }
    }
}

private val FoldShape = GenericShape { size, _ ->
    moveTo(0f, 0f)
    lineTo(size.width, size.height)
    lineTo(0f, size.height)
    close()
}

/** Rounded rectangle with a raised tab on one side of its top edge. */
private class FolderShape(private val tabOnLeft: Boolean) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val radius = with(density) { 11.dp.toPx() }
        val step = with(density) { 11.dp.toPx() }
        val w = size.width
        val h = size.height

        // Drawn with the tab on the right, then mirrored if needed
        fun x(value: Float) = if (tabOnLeft) w - value else value

        val path = Path().apply {
            moveTo(x(0f), step + radius)
            quadraticTo(x(0f), step, x(radius), step)
            lineTo(x(w * 0.52f), step)
            cubicTo(x(w * 0.59f), step, x(w * 0.59f), 0f, x(w * 0.66f), 0f)
            lineTo(x(w - radius), 0f)
            quadraticTo(x(w), 0f, x(w), radius)
            lineTo(x(w), h - radius)
            quadraticTo(x(w), h, x(w - radius), h)
            lineTo(x(radius), h)
            quadraticTo(x(0f), h, x(0f), h - radius)
            close()
        }
        return Outline.Generic(path)
    }
}