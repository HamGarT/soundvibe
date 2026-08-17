package com.hamgar.soundvibe.feature.playlists.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors

/**
 * What a shelf shows when it has nothing on it.
 *
 * A one-item `LazyColumn` rather than a plain centred `Box`, and that is the whole point of it
 * existing as a component: pull-to-refresh attaches to a *scrolling* child, so an empty shelf
 * drawn as a Box would be the one state where the gesture silently does nothing — exactly the
 * state where someone is most likely to reach for it. The list cannot actually scroll; it only
 * has to be the kind of thing a drag is offered to.
 */
@Composable
internal fun EmptyShelf(message: String, modifier: Modifier = Modifier) {
    LazyColumn(modifier = modifier.fillMaxSize()) {
        item {
            Box(
                modifier = Modifier.fillParentMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = SoundvibeColors.TextSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(24.dp),
                )
            }
        }
    }
}
