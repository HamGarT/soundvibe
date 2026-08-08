package com.hamgar.soundvibe.feature.home.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hamgar.soundvibe.core.designsystem.component.SectionLabel
import com.hamgar.soundvibe.core.designsystem.component.placeholderArtworkColor
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.domain.model.Playlist

/** Horizontally scrolling playlist covers ("crates"). */
@Composable
fun CratesRow(
    crates: List<Playlist>,
    onCrateClick: (Playlist) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = 24.dp),
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        items(crates, key = Playlist::id) { crate ->
            CrateCover(crate = crate, onClick = { onCrateClick(crate) })
        }
    }
}

@Composable
private fun CrateCover(
    crate: Playlist,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tint = placeholderArtworkColor(crate.id)

    Column(
        modifier = modifier
            .width(150.dp)
            .clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .size(150.dp)
                .background(tint, RoundedCornerShape(10.dp)),
        ) {
            SectionLabel(
                text = "${crate.trackCount} tracks",
                // The tints span near-black to pale sage, so the caption picks its own
                // contrast rather than assuming a dark cover.
                color = if (tint.luminance() > 0.4f) Color(0xFF1A1A1D) else SoundvibeColors.TextPrimary,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 14.dp, bottom = 14.dp),
            )
        }
        Spacer(modifier = Modifier.size(12.dp))
        Text(
            text = crate.name,
            style = MaterialTheme.typography.titleMedium,
            color = SoundvibeColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
