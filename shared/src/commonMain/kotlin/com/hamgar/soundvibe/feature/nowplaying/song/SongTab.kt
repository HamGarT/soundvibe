package com.hamgar.soundvibe.feature.nowplaying.song

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hamgar.soundvibe.core.designsystem.component.ArtworkImage
import com.hamgar.soundvibe.domain.model.PlaybackState
import com.hamgar.soundvibe.domain.model.artwork

/**
 * Widest the deck is ever drawn. The design's grid is 334px, but that fills the screen edge
 * to edge on a phone and crowds the metadata below it, so the deck is capped a little under
 * its nominal size. Everything inside [Turntable] is proportional, so only this number moves.
 */
private val MaxDeckSize = 300.dp

/**
 * The Song tab: the deck, and nothing else.
 *
 * The track metadata, utility row, seek bar and transport are *not* here — they are siblings
 * of this pane, owned by [com.hamgar.soundvibe.feature.nowplaying.NowPlayingScreen], so they
 * survive switching to Lyrics or Library. Only the pane itself changes; what is playing and
 * the controls for it stay put. See
 * [com.hamgar.soundvibe.feature.nowplaying.component.NowPlayingControls].
 */
@Composable
fun SongTab(
    playback: PlaybackState,
    modifier: Modifier = Modifier,
    spinRecord: Boolean = true,
) {
    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        val deck = minOf(maxWidth - 56.dp, MaxDeckSize)
        Turntable(
            isPlaying = playback.isPlaying,
            size = deck,
            spinPlatter = spinRecord,
            coverArt = {
                // The record label is 98/334 of the deck; a corner radius of half the side
                // turns ArtworkImage's rounded rect into the circle the label needs.
                val label = deck * (98f / 334f)
                ArtworkImage(
                    model = playback.currentSong?.artwork,
                    size = label,
                    cornerRadius = label / 2f,
                )
            },
        )
    }
}
