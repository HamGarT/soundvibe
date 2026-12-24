package com.hamgar.soundvibe.feature.home.component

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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hamgar.soundvibe.core.designsystem.component.ArtworkFill
import com.hamgar.soundvibe.core.designsystem.component.placeholderArtworkColor
import com.hamgar.soundvibe.domain.model.Playlist
import com.hamgar.soundvibe.domain.model.SongArtwork

// For the brighter look of your reference, try 0xFFFFA300 and 0xFFCBB2E0.
// The text color adapts automatically.
private val CardColors = listOf(Color(0xFF523139), Color(0xFF303955), Color(0xFF3B344D))

/** Position and tilt of each cover peeking out of the folder. */
private data class CoverSlot(val x: Int, val y: Int, val angle: Float)

private val CoverSlots = listOf(
    CoverSlot(x = 18, y = 14, angle = -10f),
    CoverSlot(x = 59, y = 5, angle = 2f),
    CoverSlot(x = 99, y = 13, angle = 12f),
)

@Composable
fun CratesRow(
    crates: List<Playlist>,
    artwork: Map<String, List<SongArtwork>>,
    onCrateClick: (Playlist) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        itemsIndexed(crates, key = { _, crate -> crate.id }) { index, crate ->
            CrateCard(
                crate = crate,
                artwork = artwork[crate.id].orEmpty(),
                color = CardColors[index % CardColors.size],
                onClick = { onCrateClick(crate) },
            )
        }
    }
}

@Composable
private fun CrateCard(
    crate: Playlist,
    artwork: List<SongArtwork>,
    color: Color,
    onClick: () -> Unit,
) {
    val contentColor = if (color.luminance() > 0.35f) Color(0xFF1B1B1F) else Color.White
    val coverCount = crate.trackCount.coerceIn(0, CoverSlots.size)

    Box(
        modifier = Modifier
            .size(width = 166.dp, height = 141.dp)
            .clip(RoundedCornerShape(11.dp))
            .clickable(onClick = onClick),
    ) {
        // Back of the folder, tab on the left
        Box(
            modifier = Modifier
                .padding(top = 22.dp)
                .fillMaxSize()
                .clip(FolderShape(tabOnLeft = true))
                .background(lerp(color, Color.Black, 0.18f)),
        )

        // Covers, drawn between the back and the front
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

        // Front flap, tab on the right
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(90.dp)
                .shadow(8.dp, FolderShape(tabOnLeft = false))
                .background(color),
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