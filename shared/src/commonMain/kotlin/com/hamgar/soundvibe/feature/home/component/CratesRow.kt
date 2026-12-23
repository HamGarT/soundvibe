package com.hamgar.soundvibe.feature.home.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hamgar.soundvibe.core.designsystem.component.ArtworkFill
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.domain.model.Playlist
import com.hamgar.soundvibe.domain.model.SongArtwork

private val TileWidth = 160.dp
private const val TileAspectRatio = 1f / 1.05f

@Composable
fun CratesRow(
    crates: List<Playlist>,
    covers: Map<String, SongArtwork>,
    onCrateClick: (Playlist) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(modifier = modifier.fillMaxWidth()) {
        items(crates, key = Playlist::id) { crate ->
            CrateCard(
                crate = crate,
                cover = crate.coverUri ?: covers[crate.id],
                onClick = { onCrateClick(crate) },
            )
        }
    }
}

@Composable
private fun CrateCard(
    crate: Playlist,
    cover: Any?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ink = if (cover == null) SoundvibeColors.TextPrimary else Color.White
    val shadow = if (cover == null) null else Shadow(color = Color.Black, blurRadius = 4f)

    Box(
        modifier = modifier
            .width(TileWidth)
            .aspectRatio(TileAspectRatio)
            .background(SoundvibeColors.Surface)
            .clickable(onClick = onClick),
    ) {
        if (cover != null) {
            ArtworkFill(
                model = cover,
                placeholder = {},
                modifier = Modifier.fillMaxSize(),
            )
        }

        Box(modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 13.dp)) {
            Text(
                text = "${crate.trackCount} tracks",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, shadow = shadow),
                color = ink,
                modifier = Modifier.align(Alignment.TopStart),
            )
            Text(
                text = crate.name,
                style = MaterialTheme.typography.displaySmall.copy(
                    shadow = shadow,
                    fontSize = 22.sp,
                    lineHeight = 23.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.66).sp,
                ),
                color = ink,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.BottomStart),
            )
        }
    }
}
