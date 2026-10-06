package com.hamgar.soundvibe.feature.nowplaying.song

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hamgar.soundvibe.domain.model.PlaybackState
import com.hamgar.soundvibe.domain.model.artwork

/**
 * Widest the deck is ever drawn — the design's nominal 334px. The small margin either side
 * keeps it off the very edge of the screen; everything inside [TurntableDeck] is
 * proportional, so only this number moves.
 */
private val MaxDeckSize = 500.dp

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
        val deck = minOf(maxWidth - 16.dp, MaxDeckSize)
        TurntableDeck(
            isPlaying = playback.isPlaying,
            size = deck,
            artwork = playback.currentSong?.artwork,
            spinPlatter = spinRecord,
        )
    }
}