package com.hamgar.soundvibe.feature.nowplaying.song

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hamgar.soundvibe.domain.model.SongArtwork

/**
 * The turntable deck in the player artwork area.
 *
 * The interface is identical to [Turntable] because that is what a deck is, wherever it gets
 * drawn. The rendering is the platform's choice:
 * - Android plays the `turntable.riv` animation (see `TurntableDeck.android.kt`), wiring the
 *   Rive inputs `isPlaying`, `coverArt` and `baseColor` to the playback state, the song's
 *   artwork and the current theme.
 * - iOS keeps drawing the deck by hand (the Canvas work in `turntable.kt`, which the iOS
 *   actual just delegates to), pasting [artwork] into the record label as a composable.
 */
@Composable
expect fun TurntableDeck(
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 334.dp,
    /**
     * The song's cover art. On Android it is read to bytes and pushed into the Rive `coverArt`
     * image input; on iOS it is drawn in the record label.
     */
    artwork: SongArtwork?,
    armRestAngle: Float = 6f,
    armPlayAngle: Float = -22f,
    spinPlatter: Boolean = true,
)
